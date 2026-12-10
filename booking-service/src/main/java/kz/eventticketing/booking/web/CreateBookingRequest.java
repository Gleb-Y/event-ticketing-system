package kz.eventticketing.booking.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record CreateBookingRequest(
        @Schema(example = "11111111-1111-4111-8111-111111111111")
        @NotNull UUID eventId,

        @Schema(example = "[\"22222222-2222-4222-8222-222222222221\"]")
        @NotEmpty @Size(max = 10) List<@NotNull UUID> seatIds,

        @Schema(description = "Simulated payment method. 'tok_declined' is always declined.", example = "tok_visa")
        @NotBlank @Size(max = 50) String paymentToken) {
}
