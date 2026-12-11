package kz.eventticketing.payment.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import kz.eventticketing.payment.domain.PaymentStatus;

public record PaymentStatusResponse(
        @Schema(description = "Payment identifier", example = "44444444-4444-4444-8444-444444444444")
        UUID paymentId,
        @Schema(description = "Payment outcome", example = "DECLINED", allowableValues = {"SUCCEEDED", "DECLINED"})
        PaymentStatus status,
        @Schema(description = "Reason for a declined payment", example = "TEST_CARD_DECLINED")
        String failureReason) {
}
