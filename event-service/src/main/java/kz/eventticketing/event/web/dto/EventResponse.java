package kz.eventticketing.event.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.event.domain.model.EventStatus;

public record EventResponse(
        UUID id,
        UUID organizerId,
        String title,
        String description,
        Instant startsAt,
        String venue,
        EventStatus status,
        List<SeatResponse> seats) {
}
