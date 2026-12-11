package kz.eventticketing.booking.application;

import java.util.List;
import java.util.UUID;

/**
 * Spring application event: "send these messages once the current transaction commits".
 * Handled by messaging.KafkaSagaPublisher. correlationId is propagated for the full saga.
 */
public record SagaMessages(UUID correlationId, List<OutgoingMessage> messages) {
}
