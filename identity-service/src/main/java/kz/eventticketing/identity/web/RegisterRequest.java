package kz.eventticketing.identity.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import kz.eventticketing.identity.domain.Role;

public record RegisterRequest(
        @Schema(example = "aigerim@example.kz") @NotBlank @Email @Size(max = 254) String email,
        @Schema(example = "secret-password") @NotNull @Size(min = 8, max = 72) String password,
        @Schema(example = "Aigerim S.") @NotBlank @Size(max = 120) String fullName,
        @Schema(example = "USER", allowableValues = {"USER", "ORGANISER"}) @NotNull Role role) {

    @Schema(hidden = true)
    @AssertTrue(message = "role must be USER or ORGANISER")
    public boolean isRoleSelfAssignable() {
        return role != Role.ADMIN;
    }

    // BCrypt reads at most 72 bytes, and non-Latin characters take more than one
    @Schema(hidden = true)
    @AssertTrue(message = "password must be at most 72 bytes")
    public boolean isPasswordWithinBcryptLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
