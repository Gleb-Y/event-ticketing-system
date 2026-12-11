package kz.eventticketing.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eventticketing.common.error.BusinessRuleException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentTest {

    @Test
    void recordsOneSuccessfulTransaction() {
        Payment payment = Payment.record(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new Money(new BigDecimal("12.5"), "USD"),
                null,
                Instant.parse("2026-01-01T10:00:00Z"));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.getMoney().amount()).isEqualByComparingTo("12.50");
        assertThat(payment.getTransactions()).singleElement()
                .satisfies(transaction -> assertThat(transaction.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED));
    }

    @Test
    void recordsDeclinedTransactionWithReason() {
        Payment payment = Payment.record(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new Money(new BigDecimal("12.50"), "USD"),
                "TEST_CARD_DECLINED",
                Instant.parse("2026-01-01T10:00:00Z"));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(payment.getFailureReason()).isEqualTo("TEST_CARD_DECLINED");
        assertThat(payment.getTransactions()).singleElement()
                .satisfies(transaction -> assertThat(transaction.getFailureReason()).isEqualTo("TEST_CARD_DECLINED"));
    }

    @Test
    void rejectsNegativeAmounts() {
        assertThatThrownBy(() -> new Money(new BigDecimal("-0.01"), "USD"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Amount must not be negative");
    }
}
