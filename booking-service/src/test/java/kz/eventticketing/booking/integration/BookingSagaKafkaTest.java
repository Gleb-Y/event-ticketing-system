package kz.eventticketing.booking.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.eventticketing.common.events.EventEnvelope;
import com.eventticketing.common.events.EventTypes;
import com.eventticketing.common.events.PaymentDeclined;
import com.eventticketing.common.events.PaymentSucceeded;
import com.eventticketing.common.events.SeatReservationRejected;
import com.eventticketing.common.events.SeatReserved;
import com.eventticketing.common.events.Topics;
import com.eventticketing.common.logging.CorrelationIdContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import kz.eventticketing.booking.application.BookingService;
import kz.eventticketing.booking.application.CreateBookingCommand;
import kz.eventticketing.booking.application.CurrentUser;
import kz.eventticketing.booking.application.EventCatalog;
import kz.eventticketing.booking.application.SeatInfo;
import kz.eventticketing.booking.domain.Booking;
import kz.eventticketing.booking.domain.BookingStatus;
import kz.eventticketing.booking.persistence.BookingRepository;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

/**
 * The whole saga of booking-service against real PostgreSQL and real Kafka (both in Docker).
 * The test plays the roles of event-service and payment-service: it reads booking's commands from Kafka
 * and sends their answers back. event-service's REST call is replaced by a mock.
 */
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class BookingSagaKafkaTest {

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    static final KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.1");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("JWT_SECRET", () -> "test-only-secret-with-at-least-32-bytes");
    }

    private static final UUID EVENT = UUID.randomUUID();
    private static final CurrentUser USER = new CurrentUser(UUID.randomUUID(), false);

    @MockitoBean
    private EventCatalog eventCatalog;

    @Autowired
    private BookingService bookingService;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void successPath_seatsReserved_paymentSucceeded_bookingConfirmed() throws Exception {
        UUID seat = UUID.randomUUID();
        Booking booking = createBooking("tok_visa", seat);

        // booking → event-service: reserve the seat
        assertThat(awaitMessage(Topics.SEAT_RESERVATION_COMMANDS, booking.getId(), EventTypes.SEAT_RESERVATION_REQUESTED))
                .isTrue();

        // event-service → booking: reserved  ⇒ booking → payment-service: charge
        send(Topics.SEAT_RESERVATION_RESULTS, seat.toString(), EventTypes.SEAT_RESERVED, booking.getId(),
                new SeatReserved(booking.getId(), EVENT, seat));
        assertThat(awaitMessage(Topics.PAYMENT_COMMANDS, booking.getId(), EventTypes.PAYMENT_REQUESTED)).isTrue();

        // payment-service → booking: paid  ⇒ booking → event-service: confirm the seat
        send(Topics.PAYMENT_RESULTS, booking.getId().toString(), EventTypes.PAYMENT_SUCCEEDED, booking.getId(),
                new PaymentSucceeded(booking.getId(), UUID.randomUUID(), new BigDecimal("25.00"), "USD"));
        waitUntil(() -> statusOf(booking) == BookingStatus.CONFIRMED);
        assertThat(statusOf(booking)).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(awaitMessage(Topics.SEAT_RESERVATION_COMMANDS, booking.getId(), EventTypes.SEAT_BOOKING_CONFIRMED))
                .isTrue();
    }

    @Test
    void correlationIdIsPreservedAcrossTheBookingSagaMessages() throws Exception {
        UUID seat = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        AtomicReference<Booking> created = new AtomicReference<>();
        CorrelationIdContext.run(correlationId, () -> created.set(createBooking("tok_visa", seat)));
        Booking booking = created.get();

        assertThat(awaitCorrelation(
                Topics.SEAT_RESERVATION_COMMANDS, EventTypes.SEAT_RESERVATION_REQUESTED, correlationId)).isTrue();

        send(Topics.SEAT_RESERVATION_RESULTS, seat.toString(), EventTypes.SEAT_RESERVED, correlationId,
                new SeatReserved(booking.getId(), EVENT, seat));
        assertThat(awaitCorrelation(Topics.PAYMENT_COMMANDS, EventTypes.PAYMENT_REQUESTED, correlationId)).isTrue();

        send(Topics.PAYMENT_RESULTS, booking.getId().toString(), EventTypes.PAYMENT_SUCCEEDED, correlationId,
                new PaymentSucceeded(booking.getId(), UUID.randomUUID(), new BigDecimal("25.00"), "USD"));
        assertThat(awaitCorrelation(
                Topics.SEAT_RESERVATION_COMMANDS, EventTypes.SEAT_BOOKING_CONFIRMED, correlationId)).isTrue();
    }

    @Test
    void failurePath_paymentDeclined_bookingCancelledAndSeatReleased() throws Exception {
        UUID seat = UUID.randomUUID();
        Booking booking = createBooking("tok_declined", seat);

        send(Topics.SEAT_RESERVATION_RESULTS, seat.toString(), EventTypes.SEAT_RESERVED, booking.getId(),
                new SeatReserved(booking.getId(), EVENT, seat));
        waitUntil(() -> statusOf(booking) == BookingStatus.PAYMENT_PENDING);

        send(Topics.PAYMENT_RESULTS, booking.getId().toString(), EventTypes.PAYMENT_DECLINED, booking.getId(),
                new PaymentDeclined(booking.getId(), UUID.randomUUID(), "Card declined"));
        waitUntil(() -> statusOf(booking) == BookingStatus.CANCELLED);

        assertThat(statusOf(booking)).isEqualTo(BookingStatus.CANCELLED);
        assertThat(awaitMessage(Topics.SEAT_RESERVATION_COMMANDS, booking.getId(), EventTypes.SEAT_RELEASE_REQUESTED))
                .isTrue();
    }

    @Test
    void failurePath_seatRejected_bookingCancelledAndOtherSeatReleased() throws Exception {
        UUID free = UUID.randomUUID();
        UUID taken = UUID.randomUUID();
        Booking booking = createBooking("tok_visa", free, taken);

        send(Topics.SEAT_RESERVATION_RESULTS, free.toString(), EventTypes.SEAT_RESERVED, booking.getId(),
                new SeatReserved(booking.getId(), EVENT, free));
        send(Topics.SEAT_RESERVATION_RESULTS, taken.toString(), EventTypes.SEAT_RESERVATION_REJECTED, booking.getId(),
                new SeatReservationRejected(booking.getId(), EVENT, taken, "SEAT_NOT_AVAILABLE"));
        waitUntil(() -> statusOf(booking) == BookingStatus.CANCELLED);

        assertThat(statusOf(booking)).isEqualTo(BookingStatus.CANCELLED);
        assertThat(awaitMessage(Topics.SEAT_RESERVATION_COMMANDS, booking.getId(), EventTypes.SEAT_RELEASE_REQUESTED))
                .isTrue();
    }

    @Test
    void malformedMessageGoesToDeadLetterTopic() throws Exception {
        String key = "broken-" + UUID.randomUUID();
        kafkaTemplate.send(Topics.PAYMENT_RESULTS, key, "{ this is not json").get();

        assertThat(awaitKey(Topics.PAYMENT_RESULTS + Topics.DLT_SUFFIX, key)).isTrue();
    }

    // ---------------------------------------------------------------- helpers

    private Booking createBooking(String paymentToken, UUID... seats) {
        when(eventCatalog.getSeats(EVENT)).thenReturn(java.util.Arrays.stream(seats)
                .map(id -> new SeatInfo(id, "S-" + id.toString().substring(0, 4), new BigDecimal("25"), "USD", true))
                .toList());
        return bookingService.createBooking(USER, new CreateBookingCommand(EVENT, List.of(seats), paymentToken));
    }

    private BookingStatus statusOf(Booking booking) {
        return bookingRepository.findWithSeatsById(booking.getId()).orElseThrow().getStatus();
    }

    private void send(String topic, String key, String eventType, UUID correlationId, Object payload) throws Exception {
        EventEnvelope<Object> envelope = new EventEnvelope<>(UUID.randomUUID(), eventType, Instant.now(),
                correlationId, payload);
        kafkaTemplate.send(topic, key, objectMapper.writeValueAsString(envelope)).get();
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (System.nanoTime() < deadline && !condition.getAsBoolean()) {
            Thread.sleep(200);
        }
    }

    /** True if the topic gets an envelope of this type whose correlationId is the booking id. */
    private boolean awaitMessage(String topic, UUID bookingId, String eventType) {
        return poll(topic, record -> {
            try {
                var node = objectMapper.readTree(record.value());
                return eventType.equals(node.path("eventType").asText())
                        && bookingId.toString().equals(node.path("correlationId").asText());
            } catch (Exception e) {
                return false;
            }
        });
    }

    private boolean awaitCorrelation(String topic, String eventType, UUID correlationId) {
        return poll(topic, record -> {
            try {
                var node = objectMapper.readTree(record.value());
                return eventType.equals(node.path("eventType").asText())
                        && correlationId.toString().equals(node.path("correlationId").asText());
            } catch (Exception e) {
                return false;
            }
        });
    }

    private boolean awaitKey(String topic, String key) {
        return poll(topic, record -> key.equals(record.key()));
    }

    private boolean poll(String topic, java.util.function.Predicate<ConsumerRecord<String, String>> match) {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(topic));
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (System.nanoTime() < deadline) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (match.test(record)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
