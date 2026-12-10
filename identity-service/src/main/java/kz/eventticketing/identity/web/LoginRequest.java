package kz.eventticketing.identity.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(example = "user@demo.kz") @NotBlank String email,
        @Schema(example = "user12345") @NotBlank String password) {
}
