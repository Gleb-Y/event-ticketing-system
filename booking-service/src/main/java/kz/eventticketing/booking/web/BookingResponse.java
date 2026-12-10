package kz.eventticketing.booking.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.booking.domain.BookingStatus;
import kz.eventticketing.booking.domain.SeatStatus;

public record BookingResponse(
        UUID id,
        UUID eventId,
        UUID userId,
        BookingStatus status,
        BigDecimal totalAmount,
        String currency,
        String cancelReason,
        Instant createdAt,
        List<SeatResponse> seats) {

    public record SeatResponse(UUID seatId, String seatNumber, BigDecimal price, SeatStatus status) {
    }
}
