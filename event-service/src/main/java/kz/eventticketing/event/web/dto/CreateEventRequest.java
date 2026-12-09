package kz.eventticketing.event.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

public record CreateEventRequest(
        @NotBlank String title,
        String description,
        @NotNull Instant startsAt,
        @NotBlank String venue,
        @NotNull List<@Valid CreateSeatRequest> seats) {
}
