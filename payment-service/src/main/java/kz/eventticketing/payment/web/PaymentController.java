package kz.eventticketing.payment.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.payment.application.PaymentService;
import kz.eventticketing.payment.domain.PaymentStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
@SecurityRequirement(name = "bearerAuth")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentMapper mapper;

    public PaymentController(PaymentService paymentService, PaymentMapper mapper) {
        this.paymentService = paymentService;
        this.mapper = mapper;
    }

    @Operation(summary = "Search payments by status and currency, paged")
    @GetMapping
    public PageResponse<PaymentResponse> search(
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) @Size(min = 3, max = 3) String currency,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(paymentService.search(status, currency, pageable), mapper::toResponse);
    }

    @Operation(summary = "Get a payment")
    @GetMapping("/{paymentId}")
    public PaymentResponse get(@PathVariable UUID paymentId) {
        return mapper.toResponse(paymentService.get(paymentId));
    }

    @Operation(summary = "Get a payment by booking")
    @GetMapping("/by-booking/{bookingId}")
    public PaymentResponse getByBooking(@PathVariable UUID bookingId) {
        return mapper.toResponse(paymentService.getByBooking(bookingId));
    }

    @Operation(summary = "Get payment transactions")
    @GetMapping("/{paymentId}/transactions")
    public List<PaymentTransactionResponse> transactions(@PathVariable UUID paymentId) {
        return paymentService.getWithTransactions(paymentId).getTransactions().stream()
                .map(mapper::toTransactionResponse)
                .toList();
    }

    @Operation(summary = "Get payment status")
    @GetMapping("/{paymentId}/status")
    public PaymentStatusResponse status(@PathVariable UUID paymentId) {
        return mapper.toStatusResponse(paymentService.get(paymentId));
    }

    @Operation(summary = "List declined payments (ADMIN)")
    @GetMapping("/failed")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<PaymentResponse> failed(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(paymentService.getFailed(pageable), mapper::toResponse);
    }
}
