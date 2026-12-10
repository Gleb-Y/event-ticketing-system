package kz.eventticketing.identity.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(@Schema(example = "Aigerim S.") @NotBlank @Size(max = 120) String fullName) {
}
