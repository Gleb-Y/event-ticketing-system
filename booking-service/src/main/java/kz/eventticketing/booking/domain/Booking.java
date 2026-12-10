package kz.eventticketing.booking.domain;

import com.eventticketing.common.error.BusinessRuleException;
import com.eventticketing.common.error.NotFoundException;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Aggregate root of the booking context and the state of the ticket purchase saga (see {@link BookingStatus}).
 * Every reaction to a Kafka result is a method here; each method changes the state and returns
 * which seats must be confirmed or released in event-service. The application layer only sends those commands.
 * <p>
 * {@code @Version} = optimistic locking: two concurrent changes of one booking cannot both commit.
 */
@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BookingStatus status;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "total_amount", nullable = false)),
            @AttributeOverride(name = "currency", column = @Column(name = "currency", nullable = false))
    })
    private Money total;

    /** Simulated payment method, passed to payment-service once all seats are reserved. */
    @Column(name = "payment_token", nullable = false, length = 50)
    private String paymentToken;

    @Column(name = "cancel_reason")
    private String cancelReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private Long version;

    @OneToMany(mappedBy = "booking", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BookedSeat> seats = new ArrayList<>();

    protected Booking() {
        // for JPA
    }

    // ---------------------------------------------------------------- creation

    public static Booking create(UUID userId, UUID eventId, List<SeatSelection> selections,
                                 String paymentToken, int maxSeats, Instant now) {
        if (selections == null || selections.isEmpty()) {
            throw new BusinessRuleException("A booking must contain at least one seat");
        }
        if (selections.size() > maxSeats) {
            throw new BusinessRuleException("A booking may contain at most " + maxSeats + " seats");
        }
        Set<UUID> uniqueSeatIds = new HashSet<>();
        for (SeatSelection selection : selections) {
            if (!uniqueSeatIds.add(selection.seatId())) {
                throw new BusinessRuleException("Seat " + selection.seatNumber() + " is listed twice");
            }
        }

        Booking booking = new Booking();
        booking.id = UUID.randomUUID();
        booking.userId = userId;
        booking.eventId = eventId;
        booking.status = BookingStatus.SEATS_PENDING;
        booking.paymentToken = paymentToken;
        booking.createdAt = now;

        Money total = Money.zero(selections.get(0).price().currency());
        for (SeatSelection selection : selections) {
            booking.seats.add(new BookedSeat(booking, selection));
            total = total.add(selection.price());
        }
        booking.total = total;
        return booking;
    }

    // ---------------------------------------------------------------- saga steps

    /** Result of {@link #onSeatReserved(UUID)}: what the application layer has to do next. */
    public enum ReservationOutcome {
        /** Other seats are still waiting for an answer. */
        WAITING_FOR_OTHER_SEATS,
        /** Every seat is reserved: request the payment. */
        REQUEST_PAYMENT,
        /** The booking was already cancelled: release this late-reserved seat (compensation). */
        RELEASE_THIS_SEAT,
        /** Duplicate message: nothing to do. */
        NOTHING
    }

    /** event-service reserved a seat. */
    public ReservationOutcome onSeatReserved(UUID seatId) {
        BookedSeat seat = seat(seatId);
        if (status == BookingStatus.CANCELLED) {
            if (seat.getStatus() == SeatStatus.REQUESTED) {
                seat.changeStatus(SeatStatus.RELEASED);
                return ReservationOutcome.RELEASE_THIS_SEAT;
            }
            return ReservationOutcome.NOTHING;
        }
        if (seat.getStatus() != SeatStatus.REQUESTED) {
            return ReservationOutcome.NOTHING; // redelivered message
        }
        seat.changeStatus(SeatStatus.RESERVED);
        if (seats.stream().allMatch(s -> s.getStatus() == SeatStatus.RESERVED)) {
            status = BookingStatus.PAYMENT_PENDING;
            return ReservationOutcome.REQUEST_PAYMENT;
        }
        return ReservationOutcome.WAITING_FOR_OTHER_SEATS;
    }

    /**
     * event-service refused a seat. The whole booking fails: it is cancelled and the seats that were
     * already reserved must be released (compensation). Returns the ids of the seats to release.
     */
    public List<UUID> onSeatRejected(UUID seatId, String reason) {
        BookedSeat seat = seat(seatId);
        if (seat.getStatus() == SeatStatus.REQUESTED) {
            seat.changeStatus(SeatStatus.REJECTED);
        }
        if (status != BookingStatus.SEATS_PENDING) {
            return List.of(); // already cancelled because of another seat
        }
        status = BookingStatus.CANCELLED;
        cancelReason = "SEAT_NOT_AVAILABLE: " + seat.getSeatNumber() + " (" + reason + ")";
        return releaseSeatsIn(SeatStatus.RESERVED);
    }

    /** payment-service charged the booking. Returns the ids of the seats to confirm in event-service. */
    public List<UUID> onPaymentSucceeded() {
        if (status == BookingStatus.CONFIRMED) {
            return List.of(); // redelivered message
        }
        if (status != BookingStatus.PAYMENT_PENDING) {
            throw new BusinessRuleException("Payment succeeded for booking " + id + " in status " + status);
        }
        status = BookingStatus.CONFIRMED;
        List<UUID> toConfirm = new ArrayList<>();
        for (BookedSeat seat : seats) {
            seat.changeStatus(SeatStatus.CONFIRMED);
            toConfirm.add(seat.getSeatId());
        }
        return toConfirm;
    }

    /** payment-service declined the payment: compensation. Returns the ids of the seats to release. */
    public List<UUID> onPaymentDeclined(String reason) {
        if (status == BookingStatus.CANCELLED) {
            return List.of(); // redelivered message
        }
        if (status != BookingStatus.PAYMENT_PENDING) {
            throw new BusinessRuleException("Payment declined for booking " + id + " in status " + status);
        }
        status = BookingStatus.CANCELLED;
        cancelReason = "PAYMENT_DECLINED: " + reason;
        return releaseSeatsIn(SeatStatus.RESERVED);
    }

    /**
     * The user cancels a confirmed booking. While the saga is still running the booking cannot be
     * cancelled: its result is not known yet. Returns the ids of the seats to release.
     */
    public List<UUID> cancelByUser() {
        if (status == BookingStatus.CANCELLED) {
            throw new BusinessRuleException("Booking is already cancelled");
        }
        if (status != BookingStatus.CONFIRMED) {
            throw new BusinessRuleException("Booking is still being processed, try again in a few seconds");
        }
        status = BookingStatus.CANCELLED;
        cancelReason = "CANCELLED_BY_USER";
        return releaseSeatsIn(SeatStatus.CONFIRMED);
    }

    public boolean isOwnedBy(UUID candidateUserId) {
        return userId.equals(candidateUserId);
    }

    // ---------------------------------------------------------------- helpers

    private List<UUID> releaseSeatsIn(SeatStatus currentStatus) {
        List<UUID> released = new ArrayList<>();
        for (BookedSeat seat : seats) {
            if (seat.getStatus() == currentStatus) {
                seat.changeStatus(SeatStatus.RELEASED);
                released.add(seat.getSeatId());
            }
        }
        return released;
    }

    private BookedSeat seat(UUID seatId) {
        return seats.stream()
                .filter(seat -> seat.getSeatId().equals(seatId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Seat " + seatId + " is not part of booking " + id));
    }

    // ---------------------------------------------------------------- getters

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getEventId() {
        return eventId;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public Money getTotal() {
        return total;
    }

    public String getPaymentToken() {
        return paymentToken;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<BookedSeat> getSeats() {
        return Collections.unmodifiableList(seats);
    }
}
