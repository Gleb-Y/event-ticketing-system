package kz.eventticketing.booking.application;

import java.util.List;
import java.util.UUID;

/**
 * Port to event-service. The application layer depends on this interface;
 * the HTTP implementation (timeouts + circuit breaker) lives in the client package.
 */
public interface EventCatalog {

    List<SeatInfo> getSeats(UUID eventId);
}
