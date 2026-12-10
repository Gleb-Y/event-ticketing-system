package kz.eventticketing.booking.application;

import java.util.List;
import java.util.UUID;

/**
 * Spring application event: "send these messages once the current transaction commits".
 * Handled by messaging.KafkaSagaPublisher. correlationId = booking id (the saga id).
 */
public record SagaMessages(UUID correlationId, List<OutgoingMessage> messages) {
}
