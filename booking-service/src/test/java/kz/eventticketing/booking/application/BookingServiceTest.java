package kz.eventticketing.booking.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eventticketing.common.error.BusinessRuleException;
import com.eventticketing.common.error.NotFoundException;
import com.eventticketing.common.events.EventTypes;
import com.eventticketing.common.events.PaymentRequested;
import com.eventticketing.common.events.Topics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import kz.eventticketing.booking.config.BookingProperties;
import kz.eventticketing.booking.domain.Booking;
import kz.eventticketing.booking.domain.BookingStatus;
import kz.eventticketing.booking.domain.Money;
import kz.eventticketing.booking.domain.SeatSelection;
import kz.eventticketing.booking.persistence.BookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    private static final UUID EVENT = UUID.randomUUID();
    private static final UUID SEAT = UUID.randomUUID();
    private static final CurrentUser ALICE = new CurrentUser(UUID.randomUUID(), false);
    private static final CurrentUser BOB = new CurrentUser(UUID.randomUUID(), false);

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private EventCatalog eventCatalog;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private BookingService service;

    @BeforeEach
    void setUp() {
        BookingProperties properties = new BookingProperties(
                "http://localhost:8083", Duration.ofSeconds(1), Duration.ofSeconds(1), 6);
        service = new BookingService(bookingRepository, eventCatalog, properties, eventPublisher,
                Clock.fixed(NOW, ZoneOffset.UTC), new SimpleMeterRegistry());
    }

    @Test
    void createBookingRequestsReservationOfEverySeat() {
        when(eventCatalog.getSeats(EVENT)).thenReturn(List.of(
                new SeatInfo(SEAT, "A-1", new BigDecimal("25"), "USD", true)));

        Booking booking = service.createBooking(ALICE, new CreateBookingCommand(EVENT, List.of(SEAT), "tok_visa"));

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.SEATS_PENDING);
        verify(bookingRepository).save(booking);
        OutgoingMessage message = sentMessages().get(0);
        assertThat(message.topic()).isEqualTo(Topics.SEAT_RESERVATION_COMMANDS);
        assertThat(message.key()).isEqualTo(SEAT.toString());
        assertThat(message.eventType()).isEqualTo(EventTypes.SEAT_RESERVATION_REQUESTED);
    }

    @Test
    void unknownSeatIsNotFound() {
        when(eventCatalog.getSeats(EVENT)).thenReturn(List.of());

        assertThatThrownBy(() -> service.createBooking(ALICE, new CreateBookingCommand(EVENT, List.of(SEAT), "tok_visa")))
                .isInstanceOf(NotFoundException.class);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void seatThatIsAlreadyTakenFailsFastWithConflict() {
        when(eventCatalog.getSeats(EVENT)).thenReturn(List.of(
                new SeatInfo(SEAT, "A-1", BigDecimal.TEN, "USD", false)));

        assertThatThrownBy(() -> service.createBooking(ALICE, new CreateBookingCommand(EVENT, List.of(SEAT), "tok_visa")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not available");
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void lastReservedSeatTriggersPaymentRequestWithToken() {
        Booking booking = aliceBooking("tok_declined");
        when(bookingRepository.findWithSeatsById(booking.getId())).thenReturn(Optional.of(booking));

        service.onSeatReserved(booking.getId(), SEAT);

        OutgoingMessage message = sentMessages().get(0);
        assertThat(message.topic()).isEqualTo(Topics.PAYMENT_COMMANDS);
        assertThat(message.key()).isEqualTo(booking.getId().toString());
        assertThat(((PaymentRequested) message.payload()).paymentToken()).isEqualTo("tok_declined");
    }

    @Test
    void declinedPaymentReleasesSeats() {
        Booking booking = aliceBooking("tok_declined");
        booking.onSeatReserved(SEAT);
        when(bookingRepository.findWithSeatsById(booking.getId())).thenReturn(Optional.of(booking));

        service.onPaymentDeclined(booking.getId(), "Card declined");

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        OutgoingMessage message = sentMessages().get(0);
        assertThat(message.eventType()).isEqualTo(EventTypes.SEAT_RELEASE_REQUESTED);
        assertThat(message.key()).isEqualTo(SEAT.toString());
    }

    @Test
    void userCannotSeeSomeoneElsesBooking() {
        Booking booking = aliceBooking("tok_visa");
        when(bookingRepository.findWithSeatsById(booking.getId())).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> service.getBooking(booking.getId(), BOB))
                .isInstanceOf(AccessDeniedException.class);
    }

    private Booking aliceBooking(String paymentToken) {
        return Booking.create(ALICE.id(), EVENT,
                List.of(new SeatSelection(SEAT, "A-1", new Money(new BigDecimal("25"), "USD"))),
                paymentToken, 6, NOW);
    }

    private List<OutgoingMessage> sentMessages() {
        ArgumentCaptor<SagaMessages> captor = ArgumentCaptor.forClass(SagaMessages.class);
        verify(eventPublisher).publishEvent(captor.capture());
        return captor.getValue().messages();
    }
}
