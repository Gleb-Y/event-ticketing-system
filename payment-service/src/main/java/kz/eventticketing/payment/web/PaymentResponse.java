package kz.eventticketing.payment.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import kz.eventticketing.payment.domain.PaymentStatus;

public record PaymentResponse(
        @Schema(description = "Payment identifier", example = "44444444-4444-4444-8444-444444444444")
        UUID id,
        @Schema(description = "Booking associated with this payment", example = "55555555-5555-4555-8555-555555555555")
        UUID bookingId,
        @Schema(description = "User who initiated the booking", example = "66666666-6666-4666-8666-666666666666")
        UUID userId,
        @Schema(description = "Amount charged", example = "35.00")
        BigDecimal amount,
        @Schema(description = "ISO 4217 currency code", example = "USD")
        String currency,
        @Schema(description = "Payment outcome", example = "DECLINED", allowableValues = {"SUCCEEDED", "DECLINED"})
        PaymentStatus status,
        @Schema(description = "Reason for a declined payment", example = "TEST_CARD_DECLINED")
        String failureReason,
        @Schema(description = "Time the payment was created in UTC", example = "2026-01-02T10:00:00Z")
        Instant createdAt) {
}
