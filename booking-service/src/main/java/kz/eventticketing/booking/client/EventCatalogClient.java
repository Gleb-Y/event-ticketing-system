package kz.eventticketing.booking.client;

import com.eventticketing.common.error.NotFoundException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.booking.application.EventCatalog;
import kz.eventticketing.booking.application.SeatInfo;
import kz.eventticketing.booking.config.BookingProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Synchronous REST query to event-service with connect/read timeouts and a Resilience4j circuit breaker.
 * Circuit breaker settings: resilience4j.circuitbreaker.instances.eventService in application.yaml.
 */
@Component
public class EventCatalogClient implements EventCatalog {

    private static final Logger LOGGER = LoggerFactory.getLogger(EventCatalogClient.class);
    private static final String AVAILABLE = "AVAILABLE";

    private final RestClient restClient;

    public EventCatalogClient(RestClient.Builder builder, BookingProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.readTimeout());

        this.restClient = builder
                .baseUrl(properties.eventServiceUrl())
                .requestFactory(requestFactory)
                .requestInterceptor(new BearerTokenForwardingInterceptor())
                .build();
    }

    @Override
    @CircuitBreaker(name = "eventService", fallbackMethod = "getSeatsFallback")
    public List<SeatInfo> getSeats(UUID eventId) {
        List<EventSeatResponse> seats = restClient.get()
                .uri("/api/v1/events/{eventId}/seats", eventId)
                .retrieve()
                .onStatus(status -> status.value() == HttpStatus.NOT_FOUND.value(), (request, response) -> {
                    throw new NotFoundException("Event " + eventId + " not found");
                })
                .body(new ParameterizedTypeReference<List<EventSeatResponse>>() {
                });
        if (seats == null) {
            return List.of();
        }
        return seats.stream()
                .map(seat -> new SeatInfo(seat.id(), seat.seatNumber(), seat.price().amount(),
                        seat.price().currency(), AVAILABLE.equals(seat.status())))
                .toList();
    }

    /** Fallback: called when the call failed or the circuit is open. */
    @SuppressWarnings("unused")
    private List<SeatInfo> getSeatsFallback(UUID eventId, Throwable exception) {
        if (exception instanceof NotFoundException notFound) {
            throw notFound; // a business answer from event-service, not an outage
        }
        LOGGER.warn("event-service call failed for event {}: {}", eventId, exception.toString());
        throw new EventServiceUnavailableException(eventId, exception);
    }
}
