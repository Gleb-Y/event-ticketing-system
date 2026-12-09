package com.eventticketing.common.events;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentSucceeded(
        UUID bookingId,
        UUID paymentId,
        BigDecimal amount,
        String currency) {
}
