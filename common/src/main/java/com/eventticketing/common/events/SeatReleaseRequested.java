package com.eventticketing.common.events;

import java.util.UUID;

public record SeatReleaseRequested(
        UUID bookingId,
        UUID ticketEventId,
        UUID seatId) {
}
