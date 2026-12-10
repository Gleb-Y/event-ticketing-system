package kz.eventticketing.booking.client;

import java.math.BigDecimal;
import java.util.UUID;

/** JSON shape of event-service's SeatResponse: GET /api/v1/events/{eventId}/seats. */
public record EventSeatResponse(UUID id, String seatNumber, Price price, String status) {

    public record Price(BigDecimal amount, String currency) {
    }
}
