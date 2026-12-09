package com.eventticketing.common.events;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentRequested(
        UUID bookingId,
        UUID userId,
        BigDecimal amount,
        String currency) {
}
