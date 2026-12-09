package com.eventticketing.common.events;

import java.util.UUID;

public record SeatBookingConfirmed(
        UUID bookingId,
        UUID ticketEventId,
        UUID seatId) {
}
