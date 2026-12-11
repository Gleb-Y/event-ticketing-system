package kz.eventticketing.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.eventticketing.common.events.EventEnvelope;
import com.eventticketing.common.events.EventTypes;
import com.eventticketing.common.events.PaymentRequested;
import com.eventticketing.common.events.Topics;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import kz.eventticketing.payment.application.PaymentProvider;
import kz.eventticketing.payment.domain.PaymentStatus;
import kz.eventticketing.payment.persistence.PaymentRepository;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
@Import(PaymentServiceApplicationTests.KafkaTestConfiguration.class)
class PaymentServiceApplicationTests {

    private static final Map<String, AtomicInteger> PROVIDER_ATTEMPTS = new ConcurrentHashMap<>();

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

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private PaymentProvider paymentProvider;

    @Test
    void contextLoadsWithPostgresAndKafka() {
        assertThat(paymentRepository.count()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void successfulPaymentIsStoredAndPublishedWithTheSameCorrelationId() throws Exception {
        UUID bookingId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        sendRequest(bookingId, correlationId, "tok_visa");

        JsonNode result = awaitRecord(Topics.PAYMENT_RESULTS, bookingId.toString());

        assertThat(result.path("eventType").asText()).isEqualTo(EventTypes.PAYMENT_SUCCEEDED);
        assertThat(result.path("correlationId").asText()).isEqualTo(correlationId.toString());
        assertThat(paymentRepository.findByBookingId(bookingId).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.SUCCEEDED);
    }

    @Test
    void declinedPaymentIsStoredAndPublished() throws Exception {
        UUID bookingId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        sendRequest(bookingId, correlationId, "tok_declined");

        JsonNode result = awaitRecord(Topics.PAYMENT_RESULTS, bookingId.toString());

        assertThat(result.path("eventType").asText()).isEqualTo(EventTypes.PAYMENT_DECLINED);
        assertThat(result.path("correlationId").asText()).isEqualTo(correlationId.toString());
        assertThat(result.path("payload").path("reason").asText()).isEqualTo("TEST_CARD_DECLINED");
        assertThat(paymentRepository.findByBookingId(bookingId).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.DECLINED);
    }

    @Test
    void transientProviderErrorIsRetriedBeforePublishingResult() throws Exception {
        UUID bookingId = UUID.randomUUID();
        String token = "retry-once-" + UUID.randomUUID();
        sendRequest(bookingId, UUID.randomUUID(), token);

        JsonNode result = awaitRecord(Topics.PAYMENT_RESULTS, bookingId.toString());

        assertThat(result.path("eventType").asText()).isEqualTo(EventTypes.PAYMENT_SUCCEEDED);
        assertThat(PROVIDER_ATTEMPTS.get(token).get()).isEqualTo(2);
    }

    @Test
    void exhaustedRetriesPublishTheCommandToDlt() throws Exception {
        UUID bookingId = UUID.randomUUID();
        String token = "retry-exhausted-" + UUID.randomUUID();
        sendRequest(bookingId, UUID.randomUUID(), token);

        ConsumerRecord<String, String> deadLetter = awaitKey(
                Topics.PAYMENT_COMMANDS + Topics.DLT_SUFFIX, bookingId.toString());

        assertThat(deadLetter.value()).contains(token);
        assertThat(PROVIDER_ATTEMPTS.get(token).get()).isEqualTo(4);
        assertThat(paymentRepository.findByBookingId(bookingId)).isEmpty();
    }

    @Test
    void malformedCommandIsPublishedToDltWithoutRetries() throws Exception {
        String key = "malformed-" + UUID.randomUUID();
        kafkaTemplate.send(Topics.PAYMENT_COMMANDS, key, "{ not json").get();

        ConsumerRecord<String, String> deadLetter = awaitKey(
                Topics.PAYMENT_COMMANDS + Topics.DLT_SUFFIX, key);

        assertThat(deadLetter.value()).isEqualTo("{ not json");
    }

    private void sendRequest(UUID bookingId, UUID correlationId, String token) throws Exception {
        when(paymentProvider.declineReason(token)).thenAnswer(invocation -> {
            int attempt = PROVIDER_ATTEMPTS
                    .computeIfAbsent(token, ignored -> new AtomicInteger())
                    .incrementAndGet();
            if (token.startsWith("retry-exhausted-")
                    || token.startsWith("retry-once-") && attempt == 1) {
                throw new IllegalStateException("Temporary payment provider error");
            }
            return "tok_declined".equals(token) ? Optional.of("TEST_CARD_DECLINED") : Optional.empty();
        });
        EventEnvelope<PaymentRequested> envelope = new EventEnvelope<>(
                UUID.randomUUID(),
                EventTypes.PAYMENT_REQUESTED,
                Instant.now(),
                correlationId,
                new PaymentRequested(bookingId, UUID.randomUUID(), new BigDecimal("25.00"), "USD", token));
        kafkaTemplate.send(
                        Topics.PAYMENT_COMMANDS,
                        bookingId.toString(),
                        objectMapper.writeValueAsString(envelope))
                .get();
    }

    private JsonNode awaitRecord(String topic, String key) throws Exception {
        ConsumerRecord<String, String> record = awaitKey(topic, key);
        return objectMapper.readTree(record.value());
    }

    private ConsumerRecord<String, String> awaitKey(String topic, String key) {
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "payment-test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(topic));
            long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
            while (System.nanoTime() < deadline) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (key.equals(record.key())) {
                        return record;
                    }
                }
            }
        }
        throw new AssertionError("No Kafka message with key " + key + " in " + topic);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class KafkaTestConfiguration {

        @Bean
        KafkaAdmin.NewTopics paymentTestTopics() {
            return new KafkaAdmin.NewTopics(
                    TopicBuilder.name(Topics.PAYMENT_COMMANDS).partitions(1).replicas(1).build(),
                    TopicBuilder.name(Topics.PAYMENT_COMMANDS + Topics.DLT_SUFFIX).partitions(1).replicas(1).build(),
                    TopicBuilder.name(Topics.PAYMENT_RESULTS).partitions(1).replicas(1).build());
        }
    }
}
