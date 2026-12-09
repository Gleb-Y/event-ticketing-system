package kz.eventticketing.event.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record MoneyRequest(
        @NotNull BigDecimal amount,
        @NotBlank String currency) {
}
