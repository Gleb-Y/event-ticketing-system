package kz.eventticketing.booking.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventticketing.common.error.CommonExceptionHandler;
import com.eventticketing.common.security.CommonSecurityAutoConfiguration;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.booking.application.BookingService;
import kz.eventticketing.booking.config.BookingSecurityConfig;
import kz.eventticketing.booking.domain.Booking;
import kz.eventticketing.booking.domain.Money;
import kz.eventticketing.booking.domain.SeatSelection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slice: only the controller, security and error handling are started; the service is a mock. */
@WebMvcTest(BookingController.class)
@ImportAutoConfiguration(CommonSecurityAutoConfiguration.class) // provides the JwtDecoder
@Import({BookingSecurityConfig.class, BookingMapper.class, CommonExceptionHandler.class})
@TestPropertySource(properties = "JWT_SECRET=test-only-secret-with-at-least-32-bytes")
class BookingControllerTest {

    private static final String USER_ID = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
    private static final String VALID_BODY = """
            {"eventId": "11111111-1111-4111-8111-111111111111",
             "seatIds": ["22222222-2222-4222-8222-222222222221"],
             "paymentToken": "tok_visa"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookingService bookingService;

    @Test
    void returns401WithoutToken() throws Exception {
        mockMvc.perform(post("/api/v1/bookings").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returns403ForWrongRole() throws Exception {
        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().jwt(t -> t.subject(USER_ID)).authorities(new SimpleGrantedAuthority("ROLE_ORGANISER")))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void userCannotSearchAllBookings() throws Exception {
        mockMvc.perform(get("/api/v1/bookings")
                        .with(jwt().jwt(t -> t.subject(USER_ID)).authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void returns400ForInvalidBody() throws Exception {
        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().jwt(t -> t.subject(USER_ID)).authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\": null, \"seatIds\": [], \"paymentToken\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.seatIds").exists());
    }

    @Test
    void returns201WithLocationForUser() throws Exception {
        Booking booking = Booking.create(UUID.fromString(USER_ID), UUID.fromString("11111111-1111-4111-8111-111111111111"),
                List.of(new SeatSelection(UUID.fromString("22222222-2222-4222-8222-222222222221"), "A-1",
                        new Money(new BigDecimal("25"), "USD"))),
                "tok_visa", 6, Instant.parse("2026-12-10T10:00:00Z"));
        when(bookingService.createBooking(any(), any())).thenReturn(booking);

        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().jwt(t -> t.subject(USER_ID)).authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/bookings/" + booking.getId()))
                .andExpect(jsonPath("$.status").value("SEATS_PENDING"))
                .andExpect(jsonPath("$.seats[0].seatNumber").value("A-1"));
    }
}
