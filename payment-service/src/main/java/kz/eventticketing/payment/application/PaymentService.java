package kz.eventticketing.payment.application;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import com.eventticketing.common.error.NotFoundException;
import com.eventticketing.common.events.PaymentRequested;
import kz.eventticketing.payment.domain.Money;
import kz.eventticketing.payment.domain.Payment;
import kz.eventticketing.payment.domain.PaymentStatus;
import kz.eventticketing.payment.persistence.PaymentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentProvider paymentProvider;
    private final Clock clock;
    private final Map<PaymentStatus, Counter> processedPayments;

    public PaymentService(PaymentRepository paymentRepository,
                          PaymentProvider paymentProvider,
                          Clock clock,
                          MeterRegistry meterRegistry) {
        this.paymentRepository = paymentRepository;
        this.paymentProvider = paymentProvider;
        this.clock = clock;
        this.processedPayments = new EnumMap<>(PaymentStatus.class);
        for (PaymentStatus status : PaymentStatus.values()) {
            processedPayments.put(status, Counter.builder("payments.processed")
                    .description("Payments processed by outcome")
                    .tag("outcome", status.name().toLowerCase())
                    .register(meterRegistry));
        }
    }

    @Transactional
    public PaymentResult process(PaymentRequested request) {
        var existingPayment = paymentRepository.findByBookingId(request.bookingId());
        if (existingPayment.isPresent()) {
            return new PaymentResult(existingPayment.get(), false);
        }

        String failureReason = paymentProvider.declineReason(request.paymentToken()).orElse(null);
        Payment payment = Payment.record(
                request.bookingId(),
                request.userId(),
                new Money(request.amount(), request.currency()),
                failureReason,
                clock.instant());
        paymentRepository.save(payment);
        processedPayments.get(payment.getStatus()).increment();
        return new PaymentResult(payment, true);
    }

    @Transactional(readOnly = true)
    public Page<Payment> search(PaymentStatus status, String currency, Pageable pageable) {
        return paymentRepository.search(status, currency, pageable);
    }

    @Transactional(readOnly = true)
    public Payment get(UUID paymentId) {
        return paymentRepository.findById(paymentId)
                .orElseThrow(() -> new NotFoundException("Payment " + paymentId + " not found"));
    }

    @Transactional(readOnly = true)
    public Payment getByBooking(UUID bookingId) {
        return paymentRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new NotFoundException("Payment for booking " + bookingId + " not found"));
    }

    @Transactional(readOnly = true)
    public Payment getWithTransactions(UUID paymentId) {
        return paymentRepository.findWithTransactionsById(paymentId)
                .orElseThrow(() -> new NotFoundException("Payment " + paymentId + " not found"));
    }

    @Transactional(readOnly = true)
    public Page<Payment> getFailed(Pageable pageable) {
        return paymentRepository.search(PaymentStatus.DECLINED, null, pageable);
    }
}
