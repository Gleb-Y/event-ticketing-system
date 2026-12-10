package kz.eventticketing.booking.messaging;

import com.eventticketing.common.events.EventEnvelope;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.UUID;
import kz.eventticketing.booking.application.OutgoingMessage;
import kz.eventticketing.booking.application.SagaMessages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends saga commands to Kafka only AFTER the database transaction commits, so other services never act on
 * a booking change that was rolled back. Every message is wrapped into an EventEnvelope and sent as a JSON
 * string, the same format event-service uses.
 */
@Component
public class KafkaSagaPublisher {

    private static final Logger LOGGER = LoggerFactory.getLogger(KafkaSagaPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public KafkaSagaPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper, Clock clock) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(SagaMessages sagaMessages) {
        for (OutgoingMessage message : sagaMessages.messages()) {
            EventEnvelope<Object> envelope = new EventEnvelope<>(
                    UUID.randomUUID(), message.eventType(), clock.instant(),
                    sagaMessages.correlationId(), message.payload());
            kafkaTemplate.send(message.topic(), message.key(), toJson(envelope))
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            LOGGER.error("Failed to send {} to {} (booking {})",
                                    message.eventType(), message.topic(), sagaMessages.correlationId(), error);
                        } else {
                            LOGGER.info("Sent {} to {} (booking {})",
                                    message.eventType(), message.topic(), sagaMessages.correlationId());
                        }
                    });
        }
    }

    private String toJson(EventEnvelope<Object> envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize " + envelope.eventType(), e);
        }
    }
}
