package kz.eventticketing.booking.application;

import java.util.List;
import java.util.UUID;

public record CreateBookingCommand(UUID eventId, List<UUID> seatIds, String paymentToken) {
}
