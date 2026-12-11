package kz.eventticketing.payment.web;

import java.util.UUID;
import kz.eventticketing.payment.domain.PaymentStatus;

public record PaymentStatusResponse(UUID paymentId, PaymentStatus status, String failureReason) {
}
