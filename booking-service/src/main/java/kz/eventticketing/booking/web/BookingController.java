package kz.eventticketing.booking.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.booking.application.BookingService;
import kz.eventticketing.booking.domain.Booking;
import kz.eventticketing.booking.domain.BookingStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/bookings")
@SecurityRequirement(name = "bearerAuth")
public class BookingController {

    private final BookingService bookingService;
    private final BookingMapper mapper;

    public BookingController(BookingService bookingService, BookingMapper mapper) {
        this.bookingService = bookingService;
        this.mapper = mapper;
    }

    @Operation(summary = "Book seats. Returns SEATS_PENDING; the saga then moves it to CONFIRMED or CANCELLED")
    @PostMapping
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody CreateBookingRequest request,
                                                  Authentication authentication) {
        Booking booking = bookingService.createBooking(
                CurrentUserResolver.from(authentication), mapper.toCommand(request));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(booking.getId())
                .toUri();
        return ResponseEntity.created(location).body(mapper.toResponse(booking));
    }

    @Operation(summary = "Get one booking (owner or ADMIN)")
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public BookingResponse get(@PathVariable UUID id, Authentication authentication) {
        return mapper.toResponse(bookingService.getBooking(id, CurrentUserResolver.from(authentication)));
    }

    @Operation(summary = "Seats of one booking with their saga status (owner or ADMIN)")
    @GetMapping("/{id}/seats")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public List<BookingResponse.SeatResponse> seats(@PathVariable UUID id, Authentication authentication) {
        return mapper.toSeatResponses(bookingService.getBooking(id, CurrentUserResolver.from(authentication)));
    }

    @Operation(summary = "My bookings, paged")
    @GetMapping("/my")
    @PreAuthorize("hasRole('USER')")
    public PageResponse<BookingSummaryResponse> my(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {
        return PageResponse.of(
                bookingService.getMyBookings(CurrentUserResolver.from(authentication), pageable),
                mapper::toSummary);
    }

    @Operation(summary = "Search all bookings by status and event, paged (ADMIN)")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<BookingSummaryResponse> search(
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false) UUID eventId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(bookingService.search(status, eventId, pageable), mapper::toSummary);
    }

    @Operation(summary = "Cancel a confirmed booking (owner or ADMIN); its seats are released")
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<Void> cancel(@PathVariable UUID id, Authentication authentication) {
        bookingService.cancelByUser(id, CurrentUserResolver.from(authentication));
        return ResponseEntity.noContent().build();
    }
}
