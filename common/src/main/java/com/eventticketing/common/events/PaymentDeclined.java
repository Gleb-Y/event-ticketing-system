package com.eventticketing.common.events;

import java.util.UUID;

public record PaymentDeclined(
        UUID bookingId,
        UUID paymentId,
        String reason) {
}
