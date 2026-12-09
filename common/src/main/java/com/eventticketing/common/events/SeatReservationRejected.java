package com.eventticketing.common.events;

import java.util.UUID;

public record SeatReservationRejected(
        UUID bookingId,
        UUID ticketEventId,
        UUID seatId,
        String reason) {
}
