package kz.eventticketing.booking.client;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Returned by the circuit-breaker fallback: 503 with a clear message instead of a hanging request. */
public class EventServiceUnavailableException extends ErrorResponseException {

    public EventServiceUnavailableException(java.util.UUID eventId, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE,
                ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                        "Event service is temporarily unavailable, cannot check seats of event "
                                + eventId + ". Please try again later."),
                cause);
    }
}
