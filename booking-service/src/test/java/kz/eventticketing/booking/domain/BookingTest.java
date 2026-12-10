package kz.eventticketing.booking.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eventticketing.common.error.BusinessRuleException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.booking.domain.Booking.ReservationOutcome;
import org.junit.jupiter.api.Test;

class BookingTest {

    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    private static final UUID USER = UUID.randomUUID();
    private static final UUID EVENT = UUID.randomUUID();
    private static final UUID SEAT_1 = UUID.randomUUID();
    private static final UUID SEAT_2 = UUID.randomUUID();

    private static SeatSelection seat(UUID id, String price) {
        return new SeatSelection(id, "A-" + id.toString().substring(0, 4), new Money(new BigDecimal(price), "USD"));
    }

    private static Booking twoSeatBooking() {
        return Booking.create(USER, EVENT, List.of(seat(SEAT_1, "25"), seat(SEAT_2, "30.50")), "tok_visa", 6, NOW);
    }

    // ---------- creation rules

    @Test
    void newBookingWaitsForSeatsAndSumsPrices() {
        Booking booking = twoSeatBooking();

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.SEATS_PENDING);
        assertThat(booking.getTotal()).isEqualTo(new Money(new BigDecimal("55.50"), "USD"));
        assertThat(booking.getSeats()).extracting(BookedSeat::getStatus).containsOnly(SeatStatus.REQUESTED);
    }

    @Test
    void rejectsEmptyBooking() {
        assertThatThrownBy(() -> Booking.create(USER, EVENT, List.of(), "tok_visa", 6, NOW))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void rejectsMoreSeatsThanAllowed() {
        List<SeatSelection> seats = List.of(seat(SEAT_1, "1"), seat(SEAT_2, "1"), seat(UUID.randomUUID(), "1"));

        assertThatThrownBy(() -> Booking.create(USER, EVENT, seats, "tok_visa", 2, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("at most 2");
    }

    @Test
    void rejectsTheSameSeatTwice() {
        assertThatThrownBy(() -> Booking.create(USER, EVENT, List.of(seat(SEAT_1, "1"), seat(SEAT_1, "1")),
                "tok_visa", 6, NOW))
                .isInstanceOf(BusinessRuleException.class);
    }

    // ---------- saga: success path

    @Test
    void paymentIsRequestedOnlyWhenAllSeatsAreReserved() {
        Booking booking = twoSeatBooking();

        assertThat(booking.onSeatReserved(SEAT_1)).isEqualTo(ReservationOutcome.WAITING_FOR_OTHER_SEATS);
        assertThat(booking.onSeatReserved(SEAT_2)).isEqualTo(ReservationOutcome.REQUEST_PAYMENT);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PAYMENT_PENDING);
    }

    @Test
    void duplicateSeatReservedMessageIsIgnored() {
        Booking booking = twoSeatBooking();
        booking.onSeatReserved(SEAT_1);

        assertThat(booking.onSeatReserved(SEAT_1)).isEqualTo(ReservationOutcome.NOTHING);
    }

    @Test
    void successfulPaymentConfirmsBookingAndAllSeats() {
        Booking booking = twoSeatBooking();
        booking.onSeatReserved(SEAT_1);
        booking.onSeatReserved(SEAT_2);

        List<UUID> toConfirm = booking.onPaymentSucceeded();

        assertThat(toConfirm).containsExactlyInAnyOrder(SEAT_1, SEAT_2);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(booking.onPaymentSucceeded()).isEmpty(); // idempotent
    }

    // ---------- saga: failure paths (compensation)

    @Test
    void rejectedSeatCancelsBookingAndReleasesAlreadyReservedSeats() {
        Booking booking = twoSeatBooking();
        booking.onSeatReserved(SEAT_1);

        List<UUID> toRelease = booking.onSeatRejected(SEAT_2, "SEAT_NOT_AVAILABLE");

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(toRelease).containsExactly(SEAT_1);
        assertThat(booking.getCancelReason()).startsWith("SEAT_NOT_AVAILABLE");
    }

    @Test
    void seatReservedAfterCancellationIsReleased() {
        Booking booking = twoSeatBooking();
        booking.onSeatRejected(SEAT_1, "SEAT_NOT_AVAILABLE");

        assertThat(booking.onSeatReserved(SEAT_2)).isEqualTo(ReservationOutcome.RELEASE_THIS_SEAT);
    }

    @Test
    void declinedPaymentCancelsBookingAndReleasesSeats() {
        Booking booking = twoSeatBooking();
        booking.onSeatReserved(SEAT_1);
        booking.onSeatReserved(SEAT_2);

        List<UUID> toRelease = booking.onPaymentDeclined("Card declined");

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(toRelease).containsExactlyInAnyOrder(SEAT_1, SEAT_2);
        assertThat(booking.getSeats()).extracting(BookedSeat::getStatus).containsOnly(SeatStatus.RELEASED);
    }

    @Test
    void paymentResultBeforeSeatsAreReservedIsABusinessError() {
        Booking booking = twoSeatBooking();

        assertThatThrownBy(booking::onPaymentSucceeded).isInstanceOf(BusinessRuleException.class);
    }

    // ---------- user cancellation

    @Test
    void userCanCancelOnlyConfirmedBooking() {
        Booking booking = twoSeatBooking();
        assertThatThrownBy(booking::cancelByUser).isInstanceOf(BusinessRuleException.class);

        booking.onSeatReserved(SEAT_1);
        booking.onSeatReserved(SEAT_2);
        booking.onPaymentSucceeded();

        assertThat(booking.cancelByUser()).containsExactlyInAnyOrder(SEAT_1, SEAT_2);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
    }
}
