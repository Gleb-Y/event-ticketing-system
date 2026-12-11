package kz.eventticketing.payment.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import kz.eventticketing.payment.domain.PaymentStatus;

public record PaymentTransactionResponse(
        UUID id,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        String failureReason,
        Instant createdAt) {
}
