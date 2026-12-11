package kz.eventticketing.payment.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import kz.eventticketing.payment.domain.PaymentStatus;

public record PaymentTransactionResponse(
        @Schema(description = "Transaction identifier", example = "88888888-8888-4888-8888-888888888888")
        UUID id,
        @Schema(description = "Transaction amount", example = "35.00")
        BigDecimal amount,
        @Schema(description = "ISO 4217 currency code", example = "USD")
        String currency,
        @Schema(description = "Transaction outcome", example = "DECLINED", allowableValues = {"SUCCEEDED", "DECLINED"})
        PaymentStatus status,
        @Schema(description = "Reason for a declined transaction", example = "TEST_CARD_DECLINED")
        String failureReason,
        @Schema(description = "Time the transaction was created in UTC", example = "2026-01-02T10:00:00Z")
        Instant createdAt) {
}
