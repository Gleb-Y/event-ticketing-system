package kz.eventticketing.event.application;

import java.time.Instant;
import java.util.List;

public record CreateEventCommand(
        String title,
        String description,
        Instant startsAt,
        String venue,
        List<SeatInput> seats) {
}
