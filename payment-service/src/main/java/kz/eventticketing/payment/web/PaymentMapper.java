package kz.eventticketing.payment.web;

import kz.eventticketing.payment.domain.Payment;
import kz.eventticketing.payment.domain.PaymentTransaction;
import org.springframework.stereotype.Component;

@Component
public class PaymentMapper {

    public PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getBookingId(),
                payment.getUserId(),
                payment.getMoney().amount(),
                payment.getMoney().currency(),
                payment.getStatus(),
                payment.getFailureReason(),
                payment.getCreatedAt());
    }

    public PaymentStatusResponse toStatusResponse(Payment payment) {
        return new PaymentStatusResponse(payment.getId(), payment.getStatus(), payment.getFailureReason());
    }

    public PaymentTransactionResponse toTransactionResponse(PaymentTransaction transaction) {
        return new PaymentTransactionResponse(
                transaction.getId(),
                transaction.getMoney().amount(),
                transaction.getMoney().currency(),
                transaction.getStatus(),
                transaction.getFailureReason(),
                transaction.getCreatedAt());
    }
}
