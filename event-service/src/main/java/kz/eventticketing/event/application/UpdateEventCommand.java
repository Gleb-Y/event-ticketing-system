package kz.eventticketing.event.application;

import java.time.Instant;

public record UpdateEventCommand(
        String title,
        String description,
        Instant startsAt,
        String venue) {
}
