package kz.eventticketing.booking.application;

import java.math.BigDecimal;
import java.util.UUID;

/** A seat of an event as seen by booking-service (built from event-service's answer). */
public record SeatInfo(UUID id, String seatNumber, BigDecimal price, String currency, boolean available) {
}
