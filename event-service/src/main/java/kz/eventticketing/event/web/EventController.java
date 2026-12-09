package kz.eventticketing.event.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.event.application.CreateEventCommand;
import kz.eventticketing.event.application.EventApplicationService;
import kz.eventticketing.event.domain.model.Event;
import kz.eventticketing.event.domain.model.EventStatus;
import kz.eventticketing.event.domain.model.Seat;
import kz.eventticketing.event.web.dto.CreateEventRequest;
import kz.eventticketing.event.web.dto.EventResponse;
import kz.eventticketing.event.web.dto.EventSummaryResponse;
import kz.eventticketing.event.web.dto.SeatResponse;
import kz.eventticketing.event.web.dto.UpdateEventRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/events")
@Tag(name = "Events", description = "Create, publish, and browse events and seats")
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT")
@SecurityRequirement(name = "bearerAuth")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid request or validation failure"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT"),
        @ApiResponse(responseCode = "403", description = "Insufficient role or event ownership"),
        @ApiResponse(responseCode = "404", description = "Event or seat not found"),
        @ApiResponse(responseCode = "409", description = "Event or seat state conflict")
})
public class EventController {

    private final EventApplicationService eventService;
    private final EventMapper mapper;

    public EventController(EventApplicationService eventService, EventMapper mapper) {
        this.eventService = eventService;
        this.mapper = mapper;
    }

    @PostMapping
    @PreAuthorize("hasRole('ORGANISER')")
    @Operation(
            summary = "Create an event with its seats",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "title": "Summer Concert",
                                      "description": "Open-air concert",
                                      "startsAt": "2030-07-12T18:00:00Z",
                                      "venue": "Main Hall",
                                      "seats": [
                                        {
                                          "seatNumber": "A-1",
                                          "price": {
                                            "amount": 25.00,
                                            "currency": "USD"
                                          }
                                        }
                                      ]
                                    }
                                    """))),
            responses = @ApiResponse(
                    responseCode = "201",
                    description = "Event and seats created",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = EventResponse.class),
                            examples = @ExampleObject(value = """
                                    {
                                      "id": "11111111-1111-4111-8111-111111111111",
                                      "organizerId": "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
                                      "title": "Summer Concert",
                                      "description": "Open-air concert",
                                      "startsAt": "2030-07-12T18:00:00Z",
                                      "venue": "Main Hall",
                                      "status": "DRAFT",
                                      "seats": [
                                        {
                                          "id": "22222222-2222-4222-8222-222222222221",
                                          "seatNumber": "A-1",
                                          "price": {
                                            "amount": 25.00,
                                            "currency": "USD"
                                          },
                                          "status": "AVAILABLE"
                                        }
                                      ]
                                    }
                                    """))))
    public ResponseEntity<EventResponse> createEvent(
            @Valid @RequestBody CreateEventRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID organizerId = UUID.fromString(jwt.getSubject());
        CreateEventCommand command = mapper.toCommand(request);
        Event event = eventService.createEvent(organizerId, command);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{eventId}")
                .buildAndExpand(event.getId())
                .toUri();
        return ResponseEntity.created(location).body(mapper.toResponse(event));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('USER', 'ORGANISER', 'ADMIN')")
    @Operation(summary = "Find published events")
    public Page<EventSummaryResponse> searchEvents(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String venue,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            Pageable pageable) {
        return eventService.searchPublishedEvents(title, venue, fromDate, toDate, pageable)
                .map(mapper::toSummary);
    }

    @GetMapping("/organizer")
    @PreAuthorize("hasRole('ORGANISER')")
    @Operation(summary = "Find the organizer's draft or published events")
    public Page<EventSummaryResponse> searchOrganizerEvents(
            @RequestParam EventStatus status,
            Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        return eventService.searchOrganizerEvents(UUID.fromString(jwt.getSubject()), status, pageable)
                .map(mapper::toSummary);
    }

    @GetMapping("/organizer/{eventId}")
    @PreAuthorize("hasRole('ORGANISER')")
    @Operation(summary = "Get an organizer's event, including draft details and seats")
    public EventResponse getOrganizerEvent(
            @PathVariable UUID eventId,
            @AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(eventService.getOrganizerEventWithSeats(
                eventId,
                UUID.fromString(jwt.getSubject())));
    }

    @DeleteMapping("/organizer/drafts/{eventId}")
    @PreAuthorize("hasRole('ORGANISER')")
    @Operation(summary = "Delete an organizer's draft event")
    @ApiResponse(responseCode = "204", description = "Draft event and its seats deleted")
    public ResponseEntity<Void> deleteDraftEvent(
            @PathVariable UUID eventId,
            @AuthenticationPrincipal Jwt jwt) {
        eventService.deleteDraftEvent(eventId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/organizer/published/{eventId}")
    @PreAuthorize("hasRole('ORGANISER')")
    @Operation(summary = "Delete an organizer's published event after its event date")
    @ApiResponse(responseCode = "204", description = "Past published event and its seats deleted")
    public ResponseEntity<Void> deletePastPublishedEvent(
            @PathVariable UUID eventId,
            @AuthenticationPrincipal Jwt jwt) {
        eventService.deletePastPublishedEvent(eventId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{eventId}")
    @PreAuthorize("hasAnyRole('USER', 'ORGANISER', 'ADMIN')")
    @Operation(summary = "Get a published event and its seats")
    public EventResponse getEvent(@PathVariable UUID eventId) {
        return mapper.toResponse(eventService.getPublishedEventWithSeats(eventId));
    }

    @PutMapping("/{eventId}")
    @PreAuthorize("hasRole('ORGANISER')")
    @Operation(
            summary = "Update an event",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(value = """
                                    {
                                      "title": "Summer Concert",
                                      "description": "Updated concert details",
                                      "startsAt": "2030-07-12T19:00:00Z",
                                      "venue": "Main Hall"
                                    }
                                    """))))
    public ResponseEntity<Void> updateEvent(
            @PathVariable UUID eventId,
            @Valid @RequestBody UpdateEventRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        eventService.updateEvent(eventId, UUID.fromString(jwt.getSubject()), mapper.toCommand(request));
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{eventId}/publish")
    @PreAuthorize("hasRole('ORGANISER')")
    @Operation(summary = "Publish an event with at least one seat")
    public ResponseEntity<Void> publishEvent(
            @PathVariable UUID eventId,
            @AuthenticationPrincipal Jwt jwt) {
        eventService.publishEvent(eventId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{eventId}/seats")
    @PreAuthorize("hasAnyRole('USER', 'ORGANISER', 'ADMIN')")
    @Operation(summary = "List seats and their availability for a published event")
    public List<SeatResponse> getSeats(@PathVariable UUID eventId) {
        return eventService.getPublishedEventSeats(eventId).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @GetMapping("/{eventId}/seats/{seatId}")
    @PreAuthorize("hasAnyRole('USER', 'ORGANISER', 'ADMIN')")
    @Operation(summary = "Get a seat in a published event")
    public SeatResponse getSeat(
            @PathVariable UUID eventId,
            @PathVariable UUID seatId) {
        Seat seat = eventService.getPublishedEventSeat(eventId, seatId);
        return mapper.toResponse(seat);
    }
}
