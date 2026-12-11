package kz.eventticketing.payment.application;

import java.util.Optional;

@FunctionalInterface
public interface PaymentProvider {

    Optional<String> declineReason(String paymentToken);
}
