package kz.eventticketing.booking.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** All booking-service settings, bound from the "booking.*" keys in application.yaml. */
@Validated
@ConfigurationProperties(prefix = "booking")
public record BookingProperties(
        @NotBlank String eventServiceUrl,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout,
        @Min(1) int maxSeatsPerBooking) {
}
