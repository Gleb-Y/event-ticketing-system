package com.eventticketing.common.events;

import java.time.Instant;
import java.util.UUID;

public record EventEnvelope<T>(
        UUID messageId,
        String eventType,
        Instant occurredAt,
        UUID correlationId,
        T payload) {
}
