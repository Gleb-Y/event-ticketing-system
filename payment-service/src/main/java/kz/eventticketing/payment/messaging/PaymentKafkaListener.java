package kz.eventticketing.payment.messaging;

import com.eventticketing.common.events.EventEnvelope;
import com.eventticketing.common.events.EventTypes;
import com.eventticketing.common.events.PaymentDeclined;
import com.eventticketing.common.events.PaymentRequested;
import com.eventticketing.common.events.PaymentSucceeded;
import com.eventticketing.common.events.Topics;
import com.eventticketing.common.logging.CorrelationIdContext;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import kz.eventticketing.payment.application.PaymentResult;
import kz.eventticketing.payment.application.PaymentService;
import kz.eventticketing.payment.domain.Payment;
import kz.eventticketing.payment.domain.PaymentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class PaymentKafkaListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(PaymentKafkaListener.class);

    private final ObjectMapper objectMapper;
    private final PaymentService paymentService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;

    public PaymentKafkaListener(ObjectMapper objectMapper,
                                PaymentService paymentService,
                                KafkaTemplate<String, String> kafkaTemplate,
                                Clock clock) {
        this.objectMapper = objectMapper;
        this.paymentService = paymentService;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
    }

    @KafkaListener(topics = Topics.PAYMENT_COMMANDS)
    public void consume(String message) {
        EventEnvelope<JsonNode> envelope = readEnvelope(message);
        validateEnvelope(envelope);
        PaymentRequested request = readPaymentRequested(envelope.payload());
        validateRequest(request);
        CorrelationIdContext.run(envelope.correlationId(), () -> process(envelope, request));
    }

    private void process(EventEnvelope<JsonNode> source, PaymentRequested request) {
        PaymentResult result = paymentService.process(request);
        Payment payment = result.payment();
        EventEnvelope<Object> response = responseEnvelope(source.correlationId(), payment);
        publish(response, payment.getBookingId());
        LOGGER.info("Processed payment for booking {} with status {}",
                payment.getBookingId(), payment.getStatus());
    }

    private EventEnvelope<Object> responseEnvelope(UUID correlationId, Payment payment) {
        if (payment.getStatus() == PaymentStatus.SUCCEEDED) {
            return new EventEnvelope<>(
                    UUID.randomUUID(),
                    EventTypes.PAYMENT_SUCCEEDED,
                    clock.instant(),
                    correlationId,
                    new PaymentSucceeded(
                            payment.getBookingId(),
                            payment.getId(),
                            payment.getMoney().amount(),
                            payment.getMoney().currency()));
        }
        return new EventEnvelope<>(
                UUID.randomUUID(),
                EventTypes.PAYMENT_DECLINED,
                clock.instant(),
                correlationId,
                new PaymentDeclined(payment.getBookingId(), payment.getId(), payment.getFailureReason()));
    }

    private void publish(EventEnvelope<Object> response, UUID bookingId) {
        try {
            kafkaTemplate.send(
                            Topics.PAYMENT_RESULTS,
                            bookingId.toString(),
                            objectMapper.writeValueAsString(response))
                    .get(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing payment result", exception);
        } catch (ExecutionException | TimeoutException | JsonProcessingException exception) {
            throw new IllegalStateException("Failed to publish payment result", exception);
        }
    }

    private EventEnvelope<JsonNode> readEnvelope(String message) {
        try {
            return objectMapper.readValue(message, new TypeReference<>() {
            });
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid Kafka event envelope", exception);
        }
    }

    private void validateEnvelope(EventEnvelope<JsonNode> envelope) {
        if (envelope == null
                || envelope.messageId() == null
                || !EventTypes.PAYMENT_REQUESTED.equals(envelope.eventType())
                || envelope.occurredAt() == null
                || envelope.correlationId() == null
                || envelope.payload() == null) {
            throw new IllegalArgumentException("Invalid PaymentRequested event envelope");
        }
    }

    private PaymentRequested readPaymentRequested(JsonNode payload) {
        try {
            return objectMapper.treeToValue(payload, PaymentRequested.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid PaymentRequested payload", exception);
        }
    }

    private void validateRequest(PaymentRequested request) {
        if (request == null
                || request.bookingId() == null
                || request.userId() == null
                || request.amount() == null
                || request.currency() == null
                || request.currency().length() != 3
                || request.paymentToken() == null
                || request.paymentToken().isBlank()) {
            throw new IllegalArgumentException("PaymentRequested payload is missing a required field");
        }
    }
}
