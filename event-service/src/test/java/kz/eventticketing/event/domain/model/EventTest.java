package kz.eventticketing.event.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EventTest {

    @Test
    void cannotPublishWithoutSeats() {
        Event event = new Event(
                UUID.randomUUID(),
                "Concert",
                null,
                Instant.parse("2030-01-01T18:00:00Z"),
                "Main Hall");

        assertThrows(IllegalStateException.class, event::publish);
        assertEquals(EventStatus.DRAFT, event.getStatus());
    }

    @Test
    void publishesWhenItHasAtLeastOneSeat() {
        Event event = new Event(
                UUID.randomUUID(),
                "Concert",
                null,
                Instant.parse("2030-01-01T18:00:00Z"),
                "Main Hall");
        event.addSeat(new Seat("A-1", new Money(new BigDecimal("25.00"), "USD")));

        event.publish();

        assertEquals(EventStatus.PUBLISHED, event.getStatus());
    }
}
