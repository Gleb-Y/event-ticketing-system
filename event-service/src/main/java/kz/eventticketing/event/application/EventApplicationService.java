package kz.eventticketing.event.application;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.event.domain.model.Event;
import kz.eventticketing.event.domain.model.EventStatus;
import kz.eventticketing.event.domain.model.Seat;
import kz.eventticketing.event.domain.model.SeatStatus;
import kz.eventticketing.event.persistence.EventRepository;
import kz.eventticketing.event.persistence.EventSpecifications;
import kz.eventticketing.event.persistence.SeatRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EventApplicationService {

    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;

    public EventApplicationService(EventRepository eventRepository, SeatRepository seatRepository) {
        this.eventRepository = eventRepository;
        this.seatRepository = seatRepository;
    }

    @Transactional
    public Event createEvent(UUID organizerId, CreateEventCommand command) {
        Event event = new Event(
                organizerId,
                command.title(),
                command.description(),
                command.startsAt(),
                command.venue());
        command.seats().forEach(seat -> event.addSeat(new Seat(seat.seatNumber(), seat.price())));
        return eventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public Page<Event> searchPublishedEvents(
            String title,
            String venue,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fromDate must not be after toDate");
        }
        Instant from = fromDate == null ? null : fromDate.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant toExclusive = toDate == null
                ? null
                : toDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        return eventRepository.findAll(
                EventSpecifications.publishedEvents(blankToNull(title), blankToNull(venue), from, toExclusive),
                pageable);
    }

    @Transactional(readOnly = true)
    public Page<Event> searchOrganizerEvents(UUID organizerId, EventStatus status, Pageable pageable) {
        return eventRepository.findAll(EventSpecifications.organizerEvents(organizerId, status), pageable);
    }

    @Transactional(readOnly = true)
    public Event getPublishedEvent(UUID eventId) {
        return eventRepository.findByIdAndStatus(eventId, EventStatus.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
    }

    @Transactional(readOnly = true)
    public Event getOrganizerEventWithSeats(UUID eventId, UUID organizerId) {
        Event event = eventRepository.findWithSeatsById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!event.getOrganizerId().equals(organizerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the event organizer can view it");
        }
        return event;
    }

    @Transactional(readOnly = true)
    public Event getPublishedEventWithSeats(UUID eventId) {
        Event event = eventRepository.findWithSeatsById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found");
        }
        return event;
    }

    @Transactional(readOnly = true)
    public List<Seat> getPublishedEventSeats(UUID eventId) {
        getPublishedEvent(eventId);
        return seatRepository.findByEvent_IdOrderBySeatNumber(eventId);
    }

    @Transactional(readOnly = true)
    public Seat getPublishedEventSeat(UUID eventId, UUID seatId) {
        getPublishedEvent(eventId);
        return seatRepository.findByIdAndEvent_Id(seatId, eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Seat not found"));
    }

    @Transactional
    public void updateEvent(UUID eventId, UUID organizerId, UpdateEventCommand command) {
        Event event = findOwnedEvent(eventId, organizerId);
        event.update(command.title(), command.description(), command.startsAt(), command.venue());
    }

    @Transactional
    public void publishEvent(UUID eventId, UUID organizerId) {
        Event event = findOwnedEvent(eventId, organizerId);
        try {
            event.publish();
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage(), exception);
        }
    }

    @Transactional
    public void deleteDraftEvent(UUID eventId, UUID organizerId) {
        Event event = findOwnedEvent(eventId, organizerId);
        if (event.getStatus() != EventStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft events can be deleted here");
        }
        eventRepository.delete(event);
    }

    @Transactional
    public void deletePastPublishedEvent(UUID eventId, UUID organizerId) {
        Event event = findOwnedEvent(eventId, organizerId);
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only published events can be deleted here");
        }
        LocalDate eventDate = event.getStartsAt().atZone(ZoneOffset.UTC).toLocalDate();
        if (!eventDate.isBefore(LocalDate.now(ZoneOffset.UTC))) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Published events can be deleted only after their event date has passed");
        }
        eventRepository.delete(event);
    }

    @Transactional
    public boolean reserveSeat(UUID eventId, UUID seatId) {
        Seat seat = findSeat(eventId, seatId);
        if (seat.getStatus() != SeatStatus.AVAILABLE) {
            return false;
        }
        try {
            seat.reserve();
            return true;
        } catch (IllegalStateException exception) {
            return false;
        }
    }

    @Transactional
    public void releaseSeat(UUID eventId, UUID seatId) {
        Seat seat = findSeat(eventId, seatId);
        try {
            seat.release();
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage(), exception);
        }
    }

    @Transactional
    public void confirmSeatBooking(UUID eventId, UUID seatId) {
        Seat seat = findSeat(eventId, seatId);
        if (seat.getStatus() == SeatStatus.BOOKED) {
            return;
        }
        try {
            seat.confirmBooking();
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage(), exception);
        }
    }

    private Seat findSeat(UUID eventId, UUID seatId) {
        return seatRepository.findByIdAndEvent_Id(seatId, eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Seat not found"));
    }

    private Event findOwnedEvent(UUID eventId, UUID organizerId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!event.getOrganizerId().equals(organizerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the event organizer can manage it");
        }
        return event;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
