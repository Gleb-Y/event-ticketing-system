package kz.eventticketing.payment.domain;

import com.eventticketing.common.error.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

@Embeddable
public record Money(
        @Column(name = "amount", nullable = false, precision = 12, scale = 2) BigDecimal amount,
        @Column(name = "currency", nullable = false, length = 3) String currency) {

    public Money {
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
        if (amount.signum() < 0) {
            throw new BusinessRuleException("Amount must not be negative");
        }
        if (currency.isBlank() || currency.length() != 3) {
            throw new BusinessRuleException("Currency must contain three characters");
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);
    }
}
