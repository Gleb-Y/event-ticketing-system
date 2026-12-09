package com.eventticketing.common.events;

import java.util.UUID;

public record SeatReservationRequested(
        UUID bookingId,
        UUID userId,
        UUID ticketEventId,
        UUID seatId) {
}
