package kz.eventticketing.payment.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import kz.eventticketing.payment.domain.PaymentStatus;

public record PaymentResponse(
        UUID id,
        UUID bookingId,
        UUID userId,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        String failureReason,
        Instant createdAt) {
}
