package kz.eventticketing.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import com.eventticketing.common.events.PaymentRequested;
import kz.eventticketing.payment.domain.Payment;
import kz.eventticketing.payment.domain.PaymentStatus;
import kz.eventticketing.payment.persistence.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final UUID BOOKING_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private PaymentProvider paymentProvider;

    private SimpleMeterRegistry meterRegistry;
    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        paymentService = new PaymentService(
                paymentRepository,
                paymentProvider,
                Clock.fixed(NOW, ZoneOffset.UTC),
                meterRegistry);
    }

    @Test
    void processesSuccessfulPaymentOnce() {
        when(paymentRepository.findByBookingId(BOOKING_ID)).thenReturn(Optional.empty());
        when(paymentProvider.declineReason("tok_visa")).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentResult result = paymentService.process(request("tok_visa"));

        assertThat(result.payment().getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(result.newlyCreated()).isTrue();
        assertThat(result.payment().getCreatedAt()).isEqualTo(NOW);
        assertThat(meterRegistry.get("payments.processed").tag("outcome", "succeeded").counter().count())
                .isEqualTo(1);
    }

    @Test
    void recordsDeclinedPayment() {
        when(paymentRepository.findByBookingId(BOOKING_ID)).thenReturn(Optional.empty());
        when(paymentProvider.declineReason("tok_declined")).thenReturn(Optional.of("TEST_CARD_DECLINED"));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentResult result = paymentService.process(request("tok_declined"));

        assertThat(result.payment().getStatus()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(result.payment().getFailureReason()).isEqualTo("TEST_CARD_DECLINED");
        assertThat(meterRegistry.get("payments.processed").tag("outcome", "declined").counter().count())
                .isEqualTo(1);
    }

    @Test
    void duplicateBookingReturnsExistingPaymentWithoutChargingAgain() {
        Payment existing = Payment.record(
                BOOKING_ID, USER_ID, new kz.eventticketing.payment.domain.Money(new BigDecimal("15.00"), "USD"),
                null, NOW);
        when(paymentRepository.findByBookingId(BOOKING_ID)).thenReturn(Optional.of(existing));

        PaymentResult result = paymentService.process(request("tok_visa"));

        assertThat(result.payment()).isSameAs(existing);
        assertThat(result.newlyCreated()).isFalse();
        verify(paymentProvider, never()).declineReason(any());
        verify(paymentRepository, never()).save(any());
        assertThat(meterRegistry.get("payments.processed").tag("outcome", "succeeded").counter().count()).isZero();
        assertThat(meterRegistry.get("payments.processed").tag("outcome", "declined").counter().count()).isZero();
    }

    private static PaymentRequested request(String paymentToken) {
        return new PaymentRequested(BOOKING_ID, USER_ID, new BigDecimal("15.00"), "USD", paymentToken);
    }
}
