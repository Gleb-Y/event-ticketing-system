package kz.eventticketing.event.web.dto;

import java.time.Instant;
import java.util.UUID;
import kz.eventticketing.event.domain.model.EventStatus;

public record EventSummaryResponse(
        UUID id,
        UUID organizerId,
        String title,
        String description,
        Instant startsAt,
        String venue,
        EventStatus status) {
}
