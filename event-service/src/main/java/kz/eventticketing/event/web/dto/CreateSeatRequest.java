package kz.eventticketing.event.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateSeatRequest(
        @NotBlank String seatNumber,
        @NotNull @Valid MoneyRequest price) {
}
