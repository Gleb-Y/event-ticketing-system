package kz.eventticketing.booking.domain;

import java.util.UUID;

/** A seat the user wants, with the price taken from event-service at booking time. */
public record SeatSelection(UUID seatId, String seatNumber, Money price) {
}
