package kz.eventticketing.booking.web;

import java.util.List;
import kz.eventticketing.booking.application.CreateBookingCommand;
import kz.eventticketing.booking.domain.BookedSeat;
import kz.eventticketing.booking.domain.Booking;
import org.springframework.stereotype.Component;

/** Hand-written mapper between API DTOs and the domain. Entities never leave the service. */
@Component
public class BookingMapper {

    public CreateBookingCommand toCommand(CreateBookingRequest request) {
        return new CreateBookingCommand(request.eventId(), request.seatIds(), request.paymentToken());
    }

    public BookingResponse toResponse(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getEventId(),
                booking.getUserId(),
                booking.getStatus(),
                booking.getTotal().amount(),
                booking.getTotal().currency(),
                booking.getCancelReason(),
                booking.getCreatedAt(),
                toSeatResponses(booking));
    }

    public List<BookingResponse.SeatResponse> toSeatResponses(Booking booking) {
        return booking.getSeats().stream().map(this::toSeatResponse).toList();
    }

    public BookingSummaryResponse toSummary(Booking booking) {
        return new BookingSummaryResponse(
                booking.getId(),
                booking.getEventId(),
                booking.getStatus(),
                booking.getTotal().amount(),
                booking.getTotal().currency(),
                booking.getCreatedAt());
    }

    private BookingResponse.SeatResponse toSeatResponse(BookedSeat seat) {
        return new BookingResponse.SeatResponse(
                seat.getSeatId(), seat.getSeatNumber(), seat.getPrice().amount(), seat.getStatus());
    }
}
