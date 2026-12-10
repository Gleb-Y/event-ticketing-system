package kz.eventticketing.booking.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.booking.domain.Booking;
import kz.eventticketing.booking.domain.BookingStatus;
import kz.eventticketing.booking.domain.Money;
import kz.eventticketing.booking.domain.SeatSelection;
import kz.eventticketing.booking.domain.SeatStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Runs the real Flyway migrations on a real PostgreSQL in Docker (ddl-auto=validate checks the mapping). */
@Testcontainers
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class BookingRepositoryTest {

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private BookingRepository repository;

    private static Booking booking(UUID userId, UUID eventId) {
        return Booking.create(userId, eventId,
                List.of(new SeatSelection(UUID.randomUUID(), "B-1", new Money(new BigDecimal("25"), "USD"))),
                "tok_visa", 6, Instant.now());
    }

    @Test
    void savesAndLoadsBookingWithSeats() {
        Booking saved = repository.saveAndFlush(booking(UUID.randomUUID(), UUID.randomUUID()));

        Booking loaded = repository.findWithSeatsById(saved.getId()).orElseThrow();

        assertThat(loaded.getSeats()).hasSize(1);
        assertThat(loaded.getSeats().get(0).getStatus()).isEqualTo(SeatStatus.REQUESTED);
        assertThat(loaded.getTotal().amount()).isEqualByComparingTo("25");
    }

    @Test
    void searchFiltersByStatusAndEvent() {
        UUID event = UUID.randomUUID();
        Booking confirmed = booking(UUID.randomUUID(), event);
        confirmed.onSeatReserved(confirmed.getSeats().get(0).getSeatId());
        confirmed.onPaymentSucceeded();
        repository.saveAndFlush(confirmed);
        repository.saveAndFlush(booking(UUID.randomUUID(), event)); // still SEATS_PENDING

        assertThat(repository.search(BookingStatus.CONFIRMED, event, PageRequest.of(0, 10)).getContent())
                .extracting(Booking::getId).containsExactly(confirmed.getId());
        assertThat(repository.search(null, event, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(2);
    }

    @Test
    void findsOnlyTheUsersBookings() {
        UUID alice = UUID.randomUUID();
        repository.saveAndFlush(booking(alice, UUID.randomUUID()));
        repository.saveAndFlush(booking(UUID.randomUUID(), UUID.randomUUID()));

        assertThat(repository.findByUserId(alice, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
    }
}
