package kz.eventticketing.booking.application;

import com.eventticketing.common.error.BusinessRuleException;
import com.eventticketing.common.error.NotFoundException;
import com.eventticketing.common.events.EventTypes;
import com.eventticketing.common.events.PaymentRequested;
import com.eventticketing.common.events.SeatBookingConfirmed;
import com.eventticketing.common.events.SeatReleaseRequested;
import com.eventticketing.common.events.SeatReservationRequested;
import com.eventticketing.common.events.Topics;
import com.eventticketing.common.logging.CorrelationIdContext;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import kz.eventticketing.booking.config.BookingProperties;
import kz.eventticketing.booking.domain.Booking;
import kz.eventticketing.booking.domain.BookingStatus;
import kz.eventticketing.booking.domain.Money;
import kz.eventticketing.booking.domain.SeatSelection;
import kz.eventticketing.booking.persistence.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of the booking context and the orchestrator of the ticket purchase saga.
 * Business decisions are made by the Booking aggregate; this class loads it, calls it,
 * and turns its answers into Kafka commands. Transaction boundaries live here.
 */
@Service
public class BookingService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookingRepository;
    private final EventCatalog eventCatalog;
    private final BookingProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;
    private final Counter bookingsCreated;
    private final Counter bookingsConfirmed;
    private final Counter bookingsCancelled;

    public BookingService(BookingRepository bookingRepository,
                          EventCatalog eventCatalog,
                          BookingProperties properties,
                          ApplicationEventPublisher eventPublisher,
                          Clock clock,
                          MeterRegistry meterRegistry) {
        this.bookingRepository = bookingRepository;
        this.eventCatalog = eventCatalog;
        this.properties = properties;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.bookingsCreated = Counter.builder("bookings.created")
                .description("Bookings created").register(meterRegistry);
        this.bookingsConfirmed = Counter.builder("bookings.confirmed")
                .description("Bookings confirmed after a successful payment").register(meterRegistry);
        this.bookingsCancelled = Counter.builder("bookings.cancelled")
                .description("Bookings cancelled (seat not available, payment declined, or by the user)")
                .register(meterRegistry);
    }

    // ================================================================ REST use cases

    /** Step 1 of the saga: create the booking and ask event-service to reserve every seat. */
    @Transactional
    public Booking createBooking(CurrentUser user, CreateBookingCommand command) {
        // Synchronous REST query: prices + quick availability check (timeouts + circuit breaker)
        Map<UUID, SeatInfo> seatMap = eventCatalog.getSeats(command.eventId()).stream()
                .collect(Collectors.toMap(SeatInfo::id, Function.identity()));

        List<SeatSelection> selections = command.seatIds().stream()
                .map(seatId -> toSelection(seatMap, command.eventId(), seatId))
                .toList();

        Booking booking = Booking.create(user.id(), command.eventId(), selections,
                command.paymentToken(), properties.maxSeatsPerBooking(), clock.instant());
        bookingRepository.save(booking);

        List<OutgoingMessage> messages = new ArrayList<>();
        for (SeatSelection selection : selections) {
            messages.add(seatCommand(EventTypes.SEAT_RESERVATION_REQUESTED, selection.seatId(),
                    new SeatReservationRequested(booking.getId(), user.id(), booking.getEventId(), selection.seatId())));
        }
        send(booking, messages);
        bookingsCreated.increment();
        LOGGER.info("Booking {} created for event {} with {} seats, reservation requested",
                booking.getId(), booking.getEventId(), selections.size());
        return booking;
    }

    @Transactional(readOnly = true)
    public Booking getBooking(UUID bookingId, CurrentUser user) {
        Booking booking = load(bookingId);
        checkOwnership(booking, user);
        return booking;
    }

    @Transactional(readOnly = true)
    public Page<Booking> getMyBookings(CurrentUser user, Pageable pageable) {
        return bookingRepository.findByUserId(user.id(), pageable);
    }

    @Transactional(readOnly = true)
    public Page<Booking> search(BookingStatus status, UUID eventId, Pageable pageable) {
        return bookingRepository.search(status, eventId, pageable);
    }

    @Transactional
    public void cancelByUser(UUID bookingId, CurrentUser user) {
        Booking booking = load(bookingId);
        checkOwnership(booking, user);
        List<UUID> toRelease = booking.cancelByUser();
        send(booking, releaseCommands(booking, toRelease));
        bookingsCancelled.increment();
        LOGGER.info("Booking {} cancelled by user", bookingId);
    }

    // ================================================================ saga steps (Kafka results)

    /** event-service: SeatReserved. */
    @Transactional
    public void onSeatReserved(UUID bookingId, UUID seatId) {
        Booking booking = load(bookingId);
        switch (booking.onSeatReserved(seatId)) {
            case REQUEST_PAYMENT -> {
                send(booking, List.of(new OutgoingMessage(Topics.PAYMENT_COMMANDS, booking.getId().toString(),
                        EventTypes.PAYMENT_REQUESTED,
                        new PaymentRequested(booking.getId(), booking.getUserId(), booking.getTotal().amount(),
                                booking.getTotal().currency(), booking.getPaymentToken()))));
                LOGGER.info("Booking {}: all seats reserved, payment requested", bookingId);
            }
            case RELEASE_THIS_SEAT -> {
                send(booking, releaseCommands(booking, List.of(seatId)));
                LOGGER.info("Booking {} already cancelled: releasing late-reserved seat {}", bookingId, seatId);
            }
            case WAITING_FOR_OTHER_SEATS, NOTHING -> {
                // nothing to send
            }
        }
    }

    /** event-service: SeatReservationRejected → compensation. */
    @Transactional
    public void onSeatRejected(UUID bookingId, UUID seatId, String reason) {
        Booking booking = load(bookingId);
        boolean wasActive = booking.getStatus() == BookingStatus.SEATS_PENDING;
        List<UUID> toRelease = booking.onSeatRejected(seatId, reason);
        send(booking, releaseCommands(booking, toRelease));
        if (wasActive) {
            bookingsCancelled.increment();
            LOGGER.info("Booking {} cancelled: seat {} rejected ({}), releasing {} seats",
                    bookingId, seatId, reason, toRelease.size());
        }
    }

    /** payment-service: PaymentSucceeded → confirm the seats. */
    @Transactional
    public void onPaymentSucceeded(UUID bookingId) {
        Booking booking = load(bookingId);
        boolean wasPending = booking.getStatus() == BookingStatus.PAYMENT_PENDING;
        List<OutgoingMessage> messages = new ArrayList<>();
        for (UUID seatId : booking.onPaymentSucceeded()) {
            messages.add(seatCommand(EventTypes.SEAT_BOOKING_CONFIRMED, seatId,
                    new SeatBookingConfirmed(booking.getId(), booking.getEventId(), seatId)));
        }
        send(booking, messages);
        if (wasPending) {
            bookingsConfirmed.increment();
            LOGGER.info("Booking {} confirmed", bookingId);
        }
    }

    /** payment-service: PaymentDeclined → compensation: cancel and release the seats. */
    @Transactional
    public void onPaymentDeclined(UUID bookingId, String reason) {
        Booking booking = load(bookingId);
        boolean wasPending = booking.getStatus() == BookingStatus.PAYMENT_PENDING;
        List<UUID> toRelease = booking.onPaymentDeclined(reason);
        send(booking, releaseCommands(booking, toRelease));
        if (wasPending) {
            bookingsCancelled.increment();
            LOGGER.info("Booking {} cancelled: payment declined ({})", bookingId, reason);
        }
    }

    // ================================================================ helpers

    private Booking load(UUID bookingId) {
        return bookingRepository.findWithSeatsById(bookingId)
                .orElseThrow(() -> new NotFoundException("Booking " + bookingId + " not found"));
    }

    /** Ownership rule: a user sees and cancels only their own bookings; ADMIN sees all. */
    private void checkOwnership(Booking booking, CurrentUser user) {
        if (!user.admin() && !booking.isOwnedBy(user.id())) {
            throw new AccessDeniedException("Booking belongs to another user");
        }
    }

    private SeatSelection toSelection(Map<UUID, SeatInfo> seatMap, UUID eventId, UUID seatId) {
        SeatInfo seat = seatMap.get(seatId);
        if (seat == null) {
            throw new NotFoundException("Seat " + seatId + " does not exist in event " + eventId);
        }
        if (!seat.available()) {
            throw new BusinessRuleException("Seat " + seat.seatNumber() + " is not available");
        }
        return new SeatSelection(seat.id(), seat.seatNumber(), new Money(seat.price(), seat.currency()));
    }

    private List<OutgoingMessage> releaseCommands(Booking booking, List<UUID> seatIds) {
        return seatIds.stream()
                .map(seatId -> seatCommand(EventTypes.SEAT_RELEASE_REQUESTED, seatId,
                        new SeatReleaseRequested(booking.getId(), booking.getEventId(), seatId)))
                .toList();
    }

    private static OutgoingMessage seatCommand(String eventType, UUID seatId, Object payload) {
        return new OutgoingMessage(Topics.SEAT_RESERVATION_COMMANDS, seatId.toString(), eventType, payload);
    }

    /** Hands the messages over; they are sent to Kafka only after this transaction commits. */
    private void send(Booking booking, List<OutgoingMessage> messages) {
        if (!messages.isEmpty()) {
            eventPublisher.publishEvent(new SagaMessages(
                    CorrelationIdContext.currentOr(booking.getId()), messages));
        }
    }
}
