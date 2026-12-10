package com.eventticketing.common.events;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * booking → payment-service: charge the booking.
 *
 * @param paymentToken simulated payment method chosen by the user; "tok_declined" is always declined
 *                     (used in the demo to trigger the failure path)
 */
public record PaymentRequested(
        UUID bookingId,
        UUID userId,
        BigDecimal amount,
        String currency,
        String paymentToken) {
}
