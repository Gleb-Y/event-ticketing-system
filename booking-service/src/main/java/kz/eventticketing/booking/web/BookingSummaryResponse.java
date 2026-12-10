package kz.eventticketing.booking.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import kz.eventticketing.booking.domain.BookingStatus;

/** Used in list endpoints: no seats, so the seat collection is never loaded. */
public record BookingSummaryResponse(
        UUID id,
        UUID eventId,
        BookingStatus status,
        BigDecimal totalAmount,
        String currency,
        Instant createdAt) {
}
