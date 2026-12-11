package kz.eventticketing.event.integration.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.eventticketing.common.events.EventEnvelope;
import com.eventticketing.common.events.SeatBookingConfirmed;
import com.eventticketing.common.events.SeatReleaseRequested;
import com.eventticketing.common.events.SeatReservationRejected;
import com.eventticketing.common.events.SeatReservationRequested;
import com.eventticketing.common.events.SeatReserved;
import com.eventticketing.common.logging.CorrelationIdContext;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import kz.eventticketing.event.application.EventApplicationService;
import kz.eventticketing.event.config.EventKafkaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class EventKafkaListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(EventKafkaListener.class);

    private final ObjectMapper objectMapper;
    private final EventApplicationService eventService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final EventKafkaProperties properties;

    public EventKafkaListener(
            ObjectMapper objectMapper,
            EventApplicationService eventService,
            KafkaTemplate<String, String> kafkaTemplate,
            EventKafkaProperties properties) {
        this.objectMapper = objectMapper;
        this.eventService = eventService;
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
    }

    @KafkaListener(topics = "${event.kafka.reservation-commands-topic}")
    public void consume(String message) {
        EventEnvelope<JsonNode> envelope = readEnvelope(message);
        validateEnvelope(envelope);
        CorrelationIdContext.run(envelope.correlationId(), () -> process(envelope));
    }

    private void process(EventEnvelope<JsonNode> envelope) {
        LOGGER.info("Received {}", envelope.eventType());
        JsonNode payload = envelope.payload();

        switch (envelope.eventType()) {
            case "SeatReservationRequested" -> processReservation(
                    envelope,
                    objectMapper.convertValue(payload, SeatReservationRequested.class));
            case "SeatReleaseRequested" -> processRelease(
                    objectMapper.convertValue(payload, SeatReleaseRequested.class));
            case "SeatBookingConfirmed" -> processConfirmation(
                    objectMapper.convertValue(payload, SeatBookingConfirmed.class));
            default -> throw new IllegalArgumentException("Unsupported event type: " + envelope.eventType());
        }
    }

    private void processReservation(
            EventEnvelope<JsonNode> envelope,
            SeatReservationRequested request) {
        boolean reserved = eventService.reserveSeat(request.ticketEventId(), request.seatId());
        if (reserved) {
            publishResult(
                    envelope,
                    "SeatReserved",
                    new SeatReserved(request.bookingId(), request.ticketEventId(), request.seatId()),
                    request.seatId());
        } else {
            publishResult(
                    envelope,
                    "SeatReservationRejected",
                    new SeatReservationRejected(
                            request.bookingId(),
                            request.ticketEventId(),
                            request.seatId(),
                            "SEAT_NOT_AVAILABLE"),
                    request.seatId());
        }
    }

    private void processRelease(SeatReleaseRequested request) {
        eventService.releaseSeat(request.ticketEventId(), request.seatId());
    }

    private void processConfirmation(SeatBookingConfirmed confirmation) {
        eventService.confirmSeatBooking(confirmation.ticketEventId(), confirmation.seatId());
    }

    private void publishResult(
            EventEnvelope<JsonNode> source,
            String eventType,
            Object payload,
            UUID seatId) {
        EventEnvelope<Object> result = new EventEnvelope<>(
                UUID.randomUUID(),
                eventType,
                Instant.now(),
                source.correlationId(),
                payload);
        try {
            kafkaTemplate.send(
                            properties.reservationResultsTopic(),
                            seatId.toString(),
                            objectMapper.writeValueAsString(result))
                    .get(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing seat reservation result", exception);
        } catch (ExecutionException | TimeoutException | JsonProcessingException exception) {
            throw new IllegalStateException("Failed to publish seat reservation result", exception);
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
        if (envelope.messageId() == null
                || envelope.eventType() == null
                || envelope.occurredAt() == null
                || envelope.correlationId() == null
                || envelope.payload() == null) {
            throw new IllegalArgumentException("Kafka event envelope is missing a required field");
        }
    }
}
