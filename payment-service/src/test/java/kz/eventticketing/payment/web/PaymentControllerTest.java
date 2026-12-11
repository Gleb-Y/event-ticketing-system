package kz.eventticketing.payment.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.eventticketing.common.error.CommonExceptionHandler;
import com.eventticketing.common.logging.CorrelationIdAutoConfiguration;
import com.eventticketing.common.security.CommonSecurityAutoConfiguration;
import kz.eventticketing.payment.application.PaymentService;
import kz.eventticketing.payment.domain.Money;
import kz.eventticketing.payment.domain.Payment;
import kz.eventticketing.payment.domain.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@WebMvcTest(PaymentController.class)
@Import({PaymentMapper.class, CommonExceptionHandler.class})
@ImportAutoConfiguration({CommonSecurityAutoConfiguration.class, CorrelationIdAutoConfiguration.class})
@TestPropertySource(properties = "JWT_SECRET=test-only-secret-with-at-least-32-bytes")
class PaymentControllerTest {

    private static final UUID PAYMENT_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID BOOKING_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final String CORRELATION_ID = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

    private Payment payment;

    @BeforeEach
    void setUp() {
        payment = Payment.record(
                BOOKING_ID,
                UUID.randomUUID(),
                new Money(new BigDecimal("25.00"), "USD"),
                null,
                Instant.parse("2026-01-01T10:00:00Z"));
    }

    @Test
    void listsPaymentsWithFiltersAndPagination() throws Exception {
        when(paymentService.search(eq(PaymentStatus.SUCCEEDED), eq("USD"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(payment)));

        mockMvc.perform(get("/api/v1/payments")
                        .param("status", "SUCCEEDED")
                        .param("currency", "USD")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getsPaymentAndReturnsCorrelationId() throws Exception {
        when(paymentService.get(PAYMENT_ID)).thenReturn(payment);

        mockMvc.perform(get("/api/v1/payments/{paymentId}", PAYMENT_ID)
                        .header("X-Correlation-Id", CORRELATION_ID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", CORRELATION_ID))
                .andExpect(jsonPath("$.bookingId").value(BOOKING_ID.toString()));
    }

    @Test
    void getsPaymentByBooking() throws Exception {
        when(paymentService.getByBooking(BOOKING_ID)).thenReturn(payment);

        mockMvc.perform(get("/api/v1/payments/by-booking/{bookingId}", BOOKING_ID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists());
    }

    @Test
    void getsTransactions() throws Exception {
        when(paymentService.getWithTransactions(PAYMENT_ID)).thenReturn(payment);

        mockMvc.perform(get("/api/v1/payments/{paymentId}/transactions", PAYMENT_ID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("SUCCEEDED"));
    }

    @Test
    void getsPaymentStatus() throws Exception {
        when(paymentService.get(PAYMENT_ID)).thenReturn(payment);

        mockMvc.perform(get("/api/v1/payments/{paymentId}/status", PAYMENT_ID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"));
    }

    @Test
    void listsFailedPaymentsForAdminOnly() throws Exception {
        when(paymentService.getFailed(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(payment)));

        mockMvc.perform(get("/api/v1/payments/failed")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").exists());

        mockMvc.perform(get("/api/v1/payments/failed")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsMissingTokenAndInvalidCurrency() throws Exception {
        mockMvc.perform(get("/api/v1/payments"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/payments")
                        .param("currency", "US")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isBadRequest());
    }
}
