package kz.eventticketing.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventticketing.common.events.EventEnvelope;
import com.eventticketing.common.events.SeatBookingConfirmed;
import com.eventticketing.common.events.SeatReleaseRequested;
import com.eventticketing.common.events.SeatReservationRequested;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import kz.eventticketing.event.application.CreateEventCommand;
import kz.eventticketing.event.application.EventApplicationService;
import kz.eventticketing.event.application.SeatInput;
import kz.eventticketing.event.domain.model.Event;
import kz.eventticketing.event.domain.model.EventStatus;
import kz.eventticketing.event.domain.model.Money;
import kz.eventticketing.event.persistence.EventRepository;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import kz.eventticketing.event.domain.model.SeatStatus;
import kz.eventticketing.event.persistence.SeatRepository;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class EventServiceApplicationTests {

	private static final String COMMANDS_TOPIC = "seat-reservation-commands";
	private static final String RESULTS_TOPIC = "seat-reservation-results";
	private static final String DLT_TOPIC = "seat-reservation-commands.DLT";
	private static final UUID SEEDED_EVENT_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
	private static final UUID SEEDED_SEAT_ID = UUID.fromString("22222222-2222-4222-8222-222222222221");

	@Container
	static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

	@Container
	static final KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("apache/kafka-native:3.8.0"));

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private KafkaTemplate<String, String> kafkaTemplate;

	@Autowired
	private EventApplicationService eventService;

	@Autowired
	private SeatRepository seatRepository;

	@Autowired
	private EventRepository eventRepository;

	@Autowired
	private MockMvc mockMvc;

	@DynamicPropertySource
	static void databaseProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", postgres::getJdbcUrl);
		registry.add("spring.datasource.username", postgres::getUsername);
		registry.add("spring.datasource.password", postgres::getPassword);
		registry.add("JWT_SECRET", () -> "test-only-secret-with-at-least-32-bytes");
		registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
	}

	@Test
	void contextLoads() {
	}

	@Test
	void eventAndSeatsArePersistedTogether() {
		Event event = eventService.createEvent(
				UUID.randomUUID(),
				new CreateEventCommand(
						"Integration Event",
						null,
						Instant.parse("2030-07-12T18:00:00Z"),
						"Test Hall",
						List.of(
								new SeatInput("B-1", new Money(new java.math.BigDecimal("30.00"), "USD")),
								new SeatInput("B-2", new Money(new java.math.BigDecimal("35.00"), "USD")))));

		assertEquals(2, seatRepository.findByEvent_IdOrderBySeatNumber(event.getId()).size());
	}

	@Test
	void staleSeatUpdateIsRejectedByOptimisticLocking() {
		Event event = eventService.createEvent(
				UUID.randomUUID(),
				new CreateEventCommand(
						"Concurrency Event",
						null,
						Instant.parse("2030-07-12T18:00:00Z"),
						"Test Hall",
						List.of(new SeatInput("C-1", new Money(new java.math.BigDecimal("30.00"), "USD")))));
		var seatId = seatRepository.findByEvent_IdOrderBySeatNumber(event.getId()).getFirst().getId();
		var firstRead = seatRepository.findById(seatId).orElseThrow();
		var staleRead = seatRepository.findById(seatId).orElseThrow();

		firstRead.reserve();
		seatRepository.saveAndFlush(firstRead);
		staleRead.reserve();

		assertThrows(
				ObjectOptimisticLockingFailureException.class,
				() -> seatRepository.saveAndFlush(staleRead));
	}

	@Test
	void searchAppliesEventFiltersAndPagination() {
		var result = eventService.searchPublishedEvents(
				"Sample",
				"Hall",
				java.time.LocalDate.parse("2030-01-01"),
				java.time.LocalDate.parse("2030-01-01"),
				PageRequest.of(0, 10));

		assertEquals(1, result.getTotalElements());
		assertEquals(SEEDED_EVENT_ID, result.getContent().getFirst().getId());
	}

	@Test
	void organizerCanListAndPreviewOwnDraftAndPublishedEvents() {
		UUID organizerId = UUID.randomUUID();
		Event draft = eventService.createEvent(
				organizerId,
				new CreateEventCommand(
						"Organizer Draft",
						null,
						Instant.parse("2030-07-12T18:00:00Z"),
						"Test Hall",
						List.of(new SeatInput("D-1", new Money(new java.math.BigDecimal("20.00"), "USD")))));
		Event published = eventService.createEvent(
				organizerId,
				new CreateEventCommand(
						"Organizer Published",
						null,
						Instant.parse("2030-07-13T18:00:00Z"),
						"Test Hall",
						List.of(new SeatInput("P-1", new Money(new java.math.BigDecimal("25.00"), "USD")))));
		eventService.publishEvent(published.getId(), organizerId);

		var drafts = eventService.searchOrganizerEvents(organizerId, EventStatus.DRAFT, PageRequest.of(0, 10));
		var publishedEvents =
				eventService.searchOrganizerEvents(organizerId, EventStatus.PUBLISHED, PageRequest.of(0, 10));

		assertEquals(List.of(draft.getId()), drafts.getContent().stream().map(Event::getId).toList());
		assertEquals(List.of(published.getId()), publishedEvents.getContent().stream().map(Event::getId).toList());
		Event preview = eventService.getOrganizerEventWithSeats(draft.getId(), organizerId);
		assertEquals(EventStatus.DRAFT, preview.getStatus());
		assertEquals(1, preview.getSeats().size());
		assertEquals(
				HttpStatus.FORBIDDEN,
				assertThrows(
						ResponseStatusException.class,
						() -> eventService.getOrganizerEventWithSeats(draft.getId(), UUID.randomUUID()))
						.getStatusCode());
	}

	@Test
	void openApiIncludesBearerSecurityScheme() throws Exception {
		mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
	}

	@Test
	void eventWithoutSeatsCannotBePublished() throws Exception {
		UUID organizerId = UUID.randomUUID();
		String token = "ROLE_ORGANISER";
		String body = """
				{
				  "title": "Draft Event",
				  "startsAt": "2030-07-12T18:00:00Z",
				  "venue": "Test Hall",
				  "seats": []
				}
				""";

		var createResult = mockMvc.perform(post("/api/v1/events")
						.with(jwt().jwt(jwt -> jwt.subject(organizerId.toString()))
								.authorities(new SimpleGrantedAuthority(token)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn();
		UUID eventId = UUID.fromString(
				objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asText());

		mockMvc.perform(patch("/api/v1/events/{eventId}/publish", eventId)
						.with(jwt().jwt(jwt -> jwt.subject(organizerId.toString()))
								.authorities(new SimpleGrantedAuthority(token))))
				.andExpect(status().isConflict());
	}

	@Test
	void organizerCanDeleteDraftAndPastPublishedEventsButNotCurrentOrFuturePublishedEvents() throws Exception {
		UUID organizerId = UUID.randomUUID();
		String role = "ROLE_ORGANISER";
		Event draft = eventService.createEvent(
				organizerId,
				new CreateEventCommand(
						"Draft to delete",
						null,
						Instant.parse("2030-07-12T18:00:00Z"),
						"Test Hall",
						List.of(new SeatInput("DEL-D-1", new Money(new java.math.BigDecimal("20.00"), "USD")))));
		UUID draftSeatId = draft.getSeats().getFirst().getId();

		mockMvc.perform(delete("/api/v1/events/organizer/drafts/{eventId}", draft.getId())
						.with(jwt().jwt(jwt -> jwt.subject(organizerId.toString()))
								.authorities(new SimpleGrantedAuthority(role))))
				.andExpect(status().isNoContent());
		assertFalse(eventRepository.existsById(draft.getId()));
		assertFalse(seatRepository.existsById(draftSeatId));

		Instant pastStart = LocalDate.now(ZoneOffset.UTC)
				.minusDays(1)
				.atTime(12, 0)
				.toInstant(ZoneOffset.UTC);
		Event pastPublished = eventService.createEvent(
				organizerId,
				new CreateEventCommand(
						"Past published to delete",
						null,
						pastStart,
						"Test Hall",
						List.of(new SeatInput("DEL-P-1", new Money(new java.math.BigDecimal("25.00"), "USD")))));
		eventService.publishEvent(pastPublished.getId(), organizerId);
		UUID pastSeatId = pastPublished.getSeats().getFirst().getId();

		mockMvc.perform(delete("/api/v1/events/organizer/published/{eventId}", pastPublished.getId())
						.with(jwt().jwt(jwt -> jwt.subject(organizerId.toString()))
								.authorities(new SimpleGrantedAuthority(role))))
				.andExpect(status().isNoContent());
		assertFalse(eventRepository.existsById(pastPublished.getId()));
		assertFalse(seatRepository.existsById(pastSeatId));

		Event futurePublished = eventService.createEvent(
				organizerId,
				new CreateEventCommand(
						"Future published not deletable",
						null,
						LocalDate.now(ZoneOffset.UTC).plusDays(1).atTime(12, 0).toInstant(ZoneOffset.UTC),
						"Test Hall",
						List.of(new SeatInput("DEL-F-1", new Money(new java.math.BigDecimal("30.00"), "USD")))));
		eventService.publishEvent(futurePublished.getId(), organizerId);

		mockMvc.perform(delete("/api/v1/events/organizer/published/{eventId}", futurePublished.getId())
						.with(jwt().jwt(jwt -> jwt.subject(organizerId.toString()))
								.authorities(new SimpleGrantedAuthority(role))))
				.andExpect(status().isConflict());
		assertTrue(eventRepository.existsById(futurePublished.getId()));

		Event currentDatePublished = eventService.createEvent(
				organizerId,
				new CreateEventCommand(
						"Current-date published not deletable",
						null,
						LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC),
						"Test Hall",
						List.of(new SeatInput("DEL-T-1", new Money(new java.math.BigDecimal("35.00"), "USD")))));
		eventService.publishEvent(currentDatePublished.getId(), organizerId);

		mockMvc.perform(delete("/api/v1/events/organizer/published/{eventId}", currentDatePublished.getId())
						.with(jwt().jwt(jwt -> jwt.subject(organizerId.toString()))
								.authorities(new SimpleGrantedAuthority(role))))
				.andExpect(status().isConflict());
		assertTrue(eventRepository.existsById(currentDatePublished.getId()));
	}

	@Test
	void reservationCommandReservesSeatAndPublishesResult() throws Exception {
		UUID bookingId = UUID.randomUUID();
		UUID correlationId = UUID.randomUUID();

		try (KafkaConsumer<String, String> consumer = createConsumer(RESULTS_TOPIC)) {
			EventEnvelope<SeatReservationRequested> request = new EventEnvelope<>(
					UUID.randomUUID(),
					"SeatReservationRequested",
					Instant.now(),
					correlationId,
					new SeatReservationRequested(bookingId, UUID.randomUUID(), SEEDED_EVENT_ID, SEEDED_SEAT_ID));
			kafkaTemplate.send(COMMANDS_TOPIC, SEEDED_SEAT_ID.toString(), objectMapper.writeValueAsString(request))
					.get(10, TimeUnit.SECONDS);

			ConsumerRecord<String, String> result = pollForRecord(consumer);
			JsonNode envelope = objectMapper.readTree(result.value());
			assertEquals("SeatReserved", envelope.get("eventType").asText());
			assertEquals(bookingId.toString(), envelope.at("/payload/bookingId").asText());
			assertEquals(correlationId.toString(), envelope.get("correlationId").asText());
			assertEquals(SeatStatus.RESERVED, seatStatus(SEEDED_SEAT_ID));

			sendCommand(
					SEEDED_SEAT_ID,
					"SeatBookingConfirmed",
					new SeatBookingConfirmed(bookingId, SEEDED_EVENT_ID, SEEDED_SEAT_ID));
			awaitSeatStatus(SEEDED_SEAT_ID, SeatStatus.BOOKED);
		}
	}

	@Test
	void releaseCommandReturnsReservedSeatToAvailable() throws Exception {
		UUID seatId = UUID.fromString("22222222-2222-4222-8222-222222222222");
		UUID bookingId = UUID.randomUUID();

		try (KafkaConsumer<String, String> consumer = createConsumer(RESULTS_TOPIC)) {
			sendCommand(
					seatId,
					"SeatReservationRequested",
					new SeatReservationRequested(bookingId, UUID.randomUUID(), SEEDED_EVENT_ID, seatId));
			assertEquals("SeatReserved", objectMapper.readTree(pollForRecord(consumer).value())
					.get("eventType").asText());
			awaitSeatStatus(seatId, SeatStatus.RESERVED);

			sendCommand(
					seatId,
					"SeatReleaseRequested",
					new SeatReleaseRequested(bookingId, SEEDED_EVENT_ID, seatId));
			awaitSeatStatus(seatId, SeatStatus.AVAILABLE);
		}
	}

	@Test
	void malformedCommandIsPublishedToDeadLetterTopic() throws Exception {
		try (KafkaConsumer<String, String> consumer = createConsumer(DLT_TOPIC)) {
			kafkaTemplate.send(COMMANDS_TOPIC, "malformed", "not-json")
					.get(10, TimeUnit.SECONDS);

			ConsumerRecord<String, String> deadLetter = pollForRecord(consumer);
			assertEquals("not-json", deadLetter.value());
		}
	}

	private KafkaConsumer<String, String> createConsumer(String topic) {
		Properties properties = new Properties();
		properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
		properties.put(ConsumerConfig.GROUP_ID_CONFIG, "event-test-" + UUID.randomUUID());
		properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
		properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
		properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
		KafkaConsumer<String, String> consumer = new KafkaConsumer<>(properties);
		consumer.subscribe(List.of(topic));
		consumer.poll(Duration.ofSeconds(2));
		return consumer;
	}

	private ConsumerRecord<String, String> pollForRecord(KafkaConsumer<String, String> consumer) {
		long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
		while (System.nanoTime() < deadline) {
			var records = consumer.poll(Duration.ofMillis(250));
			if (!records.isEmpty()) {
				return records.iterator().next();
			}
		}
		fail("Timed out waiting for a Kafka record");
		return null;
	}

	private void sendCommand(UUID seatId, String eventType, Object payload) throws Exception {
		EventEnvelope<Object> envelope = new EventEnvelope<>(
				UUID.randomUUID(),
				eventType,
				Instant.now(),
				UUID.randomUUID(),
				payload);
		kafkaTemplate.send(COMMANDS_TOPIC, seatId.toString(), objectMapper.writeValueAsString(envelope))
				.get(10, TimeUnit.SECONDS);
	}

	private SeatStatus seatStatus(UUID seatId) {
		return seatRepository.findById(seatId).orElseThrow().getStatus();
	}

	private void awaitSeatStatus(UUID seatId, SeatStatus expected) throws InterruptedException {
		long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
		while (System.nanoTime() < deadline) {
			if (seatStatus(seatId) == expected) {
				return;
			}
			Thread.sleep(100);
		}
		assertEquals(expected, seatStatus(seatId));
	}
}
