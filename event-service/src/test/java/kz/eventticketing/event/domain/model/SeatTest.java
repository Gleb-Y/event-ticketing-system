package kz.eventticketing.event.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class SeatTest {

    @Test
    void reservationAndReleaseUpdateAvailability() {
        Seat seat = new Seat("A-1", new Money(new BigDecimal("25.00"), "USD"));

        seat.reserve();

        assertEquals(SeatStatus.RESERVED, seat.getStatus());
        seat.release();
        assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
    }

    @Test
    void onlyAvailableSeatsCanBeReserved() {
        Seat seat = new Seat("A-1", new Money(new BigDecimal("25.00"), "USD"));
        seat.reserve();

        assertThrows(IllegalStateException.class, seat::reserve);
    }

    @Test
    void onlyReservedSeatsCanBeConfirmed() {
        Seat seat = new Seat("A-1", new Money(new BigDecimal("25.00"), "USD"));

        assertThrows(IllegalStateException.class, seat::confirmBooking);
        seat.reserve();
        seat.confirmBooking();

        assertEquals(SeatStatus.BOOKED, seat.getStatus());
    }
}
