package kz.eventticketing.event.web;

import java.util.List;
import kz.eventticketing.event.application.CreateEventCommand;
import kz.eventticketing.event.application.SeatInput;
import kz.eventticketing.event.application.UpdateEventCommand;
import kz.eventticketing.event.domain.model.Event;
import kz.eventticketing.event.domain.model.Money;
import kz.eventticketing.event.domain.model.Seat;
import kz.eventticketing.event.web.dto.CreateEventRequest;
import kz.eventticketing.event.web.dto.EventResponse;
import kz.eventticketing.event.web.dto.EventSummaryResponse;
import kz.eventticketing.event.web.dto.MoneyRequest;
import kz.eventticketing.event.web.dto.MoneyResponse;
import kz.eventticketing.event.web.dto.SeatResponse;
import kz.eventticketing.event.web.dto.UpdateEventRequest;
import org.springframework.stereotype.Component;

@Component
public class EventMapper {

    public CreateEventCommand toCommand(CreateEventRequest request) {
        List<SeatInput> seats = request.seats().stream()
                .map(seat -> new SeatInput(seat.seatNumber(), toMoney(seat.price())))
                .toList();
        return new CreateEventCommand(
                request.title(),
                request.description(),
                request.startsAt(),
                request.venue(),
                seats);
    }

    public UpdateEventCommand toCommand(UpdateEventRequest request) {
        return new UpdateEventCommand(
                request.title(),
                request.description(),
                request.startsAt(),
                request.venue());
    }

    public EventResponse toResponse(Event event) {
        return new EventResponse(
                event.getId(),
                event.getOrganizerId(),
                event.getTitle(),
                event.getDescription(),
                event.getStartsAt(),
                event.getVenue(),
                event.getStatus(),
                event.getSeats().stream().map(this::toResponse).toList());
    }

    public EventSummaryResponse toSummary(Event event) {
        return new EventSummaryResponse(
                event.getId(),
                event.getOrganizerId(),
                event.getTitle(),
                event.getDescription(),
                event.getStartsAt(),
                event.getVenue(),
                event.getStatus());
    }

    public SeatResponse toResponse(Seat seat) {
        return new SeatResponse(
                seat.getId(),
                seat.getSeatNumber(),
                toResponse(seat.getPrice()),
                seat.getStatus());
    }

    private Money toMoney(MoneyRequest request) {
        return new Money(request.amount(), request.currency());
    }

    private MoneyResponse toResponse(Money money) {
        return new MoneyResponse(money.getAmount(), money.getCurrency());
    }
}
