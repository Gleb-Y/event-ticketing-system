package kz.eventticketing.payment.application;

import kz.eventticketing.payment.domain.Payment;

public record PaymentResult(Payment payment, boolean newlyCreated) {
}
