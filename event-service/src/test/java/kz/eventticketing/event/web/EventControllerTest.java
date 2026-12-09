package kz.eventticketing.event.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventticketing.common.error.CommonExceptionHandler;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.event.EventSecurityConfiguration;
import kz.eventticketing.event.application.EventApplicationService;
import kz.eventticketing.event.domain.model.Event;
import kz.eventticketing.event.domain.model.EventStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(EventController.class)
@Import({EventSecurityConfiguration.class, EventMapper.class, CommonExceptionHandler.class})
@TestPropertySource(properties = "JWT_SECRET=test-only-secret-with-at-least-32-bytes")
class EventControllerTest {

    private static final UUID ORGANIZER_ID = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
    private static final UUID EVENT_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EventApplicationService eventService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void createEventReturnsCreatedAndLocation() throws Exception {
        Event event = mock(Event.class);
        when(event.getId()).thenReturn(EVENT_ID);
        when(event.getOrganizerId()).thenReturn(ORGANIZER_ID);
        when(event.getTitle()).thenReturn("Concert");
        when(event.getDescription()).thenReturn(null);
        when(event.getStartsAt()).thenReturn(Instant.parse("2030-07-12T18:00:00Z"));
        when(event.getVenue()).thenReturn("Main Hall");
        when(event.getStatus()).thenReturn(EventStatus.DRAFT);
        when(event.getSeats()).thenReturn(List.of());
        when(eventService.createEvent(eq(ORGANIZER_ID), any())).thenReturn(event);

        mockMvc.perform(post("/api/v1/events")
                        .with(jwt().jwt(token -> token.subject(ORGANIZER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANISER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Concert",
                                  "startsAt": "2030-07-12T18:00:00Z",
                                  "venue": "Main Hall",
                                  "seats": []
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith(EVENT_ID.toString())));
    }

    @Test
    void createEventRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Concert",
                                  "startsAt": "2030-07-12T18:00:00Z",
                                  "venue": "Main Hall",
                                  "seats": []
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createEventRequiresOrganizerRole() throws Exception {
        mockMvc.perform(post("/api/v1/events")
                        .with(jwt().jwt(token -> token.subject(ORGANIZER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Concert",
                                  "startsAt": "2030-07-12T18:00:00Z",
                                  "venue": "Main Hall",
                                  "seats": []
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void invalidCreateRequestReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/events")
                        .with(jwt().jwt(token -> token.subject(ORGANIZER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANISER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "",
                                  "venue": "Main Hall",
                                  "seats": []
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void searchUsesPageableAndEventFilters() throws Exception {
        Page<Event> events = new PageImpl<>(List.of());
        when(eventService.searchPublishedEvents(anyString(), anyString(), any(), any(), any()))
                .thenReturn(events);

        mockMvc.perform(get("/api/v1/events")
                        .with(jwt().jwt(token -> token.subject(ORGANIZER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .param("page", "0")
                        .param("size", "10")
                        .param("title", "concert")
                        .param("venue", "hall")
                        .param("fromDate", "2030-01-01")
                        .param("toDate", "2030-12-31"))
                .andExpect(status().isOk());

        verify(eventService).searchPublishedEvents(
                eq("concert"),
                eq("hall"),
                eq(LocalDate.parse("2030-01-01")),
                eq(LocalDate.parse("2030-12-31")),
                any());
    }

    @Test
    void organizerCanSearchEventsByStatus() throws Exception {
        when(eventService.searchOrganizerEvents(eq(ORGANIZER_ID), eq(EventStatus.DRAFT), any()))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/v1/events/organizer")
                        .with(jwt().jwt(token -> token.subject(ORGANIZER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANISER")))
                        .param("status", "DRAFT")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        verify(eventService).searchOrganizerEvents(eq(ORGANIZER_ID), eq(EventStatus.DRAFT), any());
    }

    @Test
    void organizerCanPreviewOwnDraftWithSeats() throws Exception {
        Event event = mock(Event.class);
        when(event.getId()).thenReturn(EVENT_ID);
        when(event.getOrganizerId()).thenReturn(ORGANIZER_ID);
        when(event.getTitle()).thenReturn("Draft Concert");
        when(event.getDescription()).thenReturn(null);
        when(event.getStartsAt()).thenReturn(Instant.parse("2030-07-12T18:00:00Z"));
        when(event.getVenue()).thenReturn("Main Hall");
        when(event.getStatus()).thenReturn(EventStatus.DRAFT);
        when(event.getSeats()).thenReturn(List.of());
        when(eventService.getOrganizerEventWithSeats(EVENT_ID, ORGANIZER_ID)).thenReturn(event);

        mockMvc.perform(get("/api/v1/events/organizer/{eventId}", EVENT_ID)
                        .with(jwt().jwt(token -> token.subject(ORGANIZER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANISER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.seats").isArray());
    }

    @Test
    void regularUserCannotSearchOrganizerEvents() throws Exception {
        mockMvc.perform(get("/api/v1/events/organizer")
                        .with(jwt().jwt(token -> token.subject(ORGANIZER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .param("status", "DRAFT")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isForbidden());
    }
}
