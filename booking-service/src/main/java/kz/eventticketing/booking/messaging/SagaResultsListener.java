package kz.eventticketing.booking.messaging;

import com.eventticketing.common.events.EventEnvelope;
import com.eventticketing.common.events.EventTypes;
import com.eventticketing.common.events.PaymentDeclined;
import com.eventticketing.common.events.PaymentSucceeded;
import com.eventticketing.common.events.SeatReservationRejected;
import com.eventticketing.common.events.SeatReserved;
import com.eventticketing.common.events.Topics;
import com.eventticketing.common.logging.CorrelationIdContext;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.eventticketing.booking.application.BookingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Receives the answers of event-service and payment-service and moves the saga forward.
 * Messages are JSON strings: an EventEnvelope whose eventType says which record the payload is.
 */
@Component
public class SagaResultsListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(SagaResultsListener.class);

    private final ObjectMapper objectMapper;
    private final BookingService bookingService;

    public SagaResultsListener(ObjectMapper objectMapper, BookingService bookingService) {
        this.objectMapper = objectMapper;
        this.bookingService = bookingService;
    }

    @KafkaListener(topics = {Topics.SEAT_RESERVATION_RESULTS, Topics.PAYMENT_RESULTS})
    public void consume(String message) {
        EventEnvelope<JsonNode> envelope = readEnvelope(message);
        validateEnvelope(envelope);
        CorrelationIdContext.run(envelope.correlationId(), () -> process(envelope));
    }

    private void process(EventEnvelope<JsonNode> envelope) {
        LOGGER.info("Received {} (correlation {})", envelope.eventType(), envelope.correlationId());

        switch (envelope.eventType()) {
            case EventTypes.SEAT_RESERVED -> {
                SeatReserved event = payload(envelope, SeatReserved.class);
                bookingService.onSeatReserved(event.bookingId(), event.seatId());
            }
            case EventTypes.SEAT_RESERVATION_REJECTED -> {
                SeatReservationRejected event = payload(envelope, SeatReservationRejected.class);
                bookingService.onSeatRejected(event.bookingId(), event.seatId(), event.reason());
            }
            case EventTypes.PAYMENT_SUCCEEDED -> {
                PaymentSucceeded event = payload(envelope, PaymentSucceeded.class);
                bookingService.onPaymentSucceeded(event.bookingId());
            }
            case EventTypes.PAYMENT_DECLINED -> {
                PaymentDeclined event = payload(envelope, PaymentDeclined.class);
                bookingService.onPaymentDeclined(event.bookingId(), event.reason());
            }
            default -> throw new IllegalArgumentException("Unsupported event type: " + envelope.eventType());
        }
    }

    private void validateEnvelope(EventEnvelope<JsonNode> envelope) {
        if (envelope == null
                || envelope.messageId() == null
                || envelope.eventType() == null
                || envelope.occurredAt() == null
                || envelope.correlationId() == null
                || envelope.payload() == null) {
            throw new IllegalArgumentException("Kafka event envelope is missing a required field");
        }
    }

    private EventEnvelope<JsonNode> readEnvelope(String message) {
        EventEnvelope<JsonNode> envelope;
        try {
            envelope = objectMapper.readValue(message, new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid Kafka event envelope", e);
        }
        if (envelope.messageId() == null || envelope.eventType() == null || envelope.payload() == null) {
            throw new IllegalArgumentException("Kafka event envelope is missing a required field");
        }
        return envelope;
    }

    private <T> T payload(EventEnvelope<JsonNode> envelope, Class<T> type) {
        try {
            return objectMapper.treeToValue(envelope.payload(), type);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid payload for " + envelope.eventType(), e);
        }
    }
}
