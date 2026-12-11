# Testcontainers examples

The services already declare the Testcontainers JUnit, PostgreSQL and Kafka test dependencies. Reuse those managed versions and follow the real integration tests in `payment-service/src/test` and `booking-service/src/test`; no separate test framework or manual containers are needed.

## PostgreSQL

Use the service's normal `test` profile and replace its datasource settings with the container values:

```java
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class RepositoryIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
}
```

Flyway runs the same migrations as the service; keep `ddl-auto=validate`.

## Kafka

For a Kafka integration test, start Kafka with Testcontainers and override the service bootstrap address:

```java
@Container
static final KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.1");

@DynamicPropertySource
static void kafkaProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
}
```

Send the same `EventEnvelope` JSON the service consumes, then assert the persisted state and produced event. For consumers, include a retry case and verify that an exhausted or malformed message reaches `<source-topic>.DLT`. `PaymentServiceApplicationTests` and `BookingSagaKafkaTest` show complete examples, including topic setup and polling.

## Service test pattern

1. Use JUnit 5 and Mockito for domain/application rules.
2. Use `@WebMvcTest` for controller status codes, validation, and 401/403 behavior.
3. Use PostgreSQL Testcontainers for migrations and persistence.
4. Add Kafka Testcontainers only for services that consume or produce Kafka events.
5. Keep tests scoped to the service owner; this shared guide is a pattern, not a requirement for writing every service's tests.
