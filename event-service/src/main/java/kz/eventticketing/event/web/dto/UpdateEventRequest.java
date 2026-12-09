package kz.eventticketing.event.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record UpdateEventRequest(
        @NotBlank String title,
        String description,
        @NotNull Instant startsAt,
        @NotBlank String venue) {
}
