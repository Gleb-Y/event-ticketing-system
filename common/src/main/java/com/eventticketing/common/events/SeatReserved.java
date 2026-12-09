package com.eventticketing.common.events;

import java.util.UUID;

public record SeatReserved(
        UUID bookingId,
        UUID ticketEventId,
        UUID seatId) {
}
