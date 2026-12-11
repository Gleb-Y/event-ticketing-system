package kz.eventticketing.identity.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eventticketing.common.error.CommonExceptionHandler;
import com.eventticketing.common.security.CommonSecurityAutoConfiguration;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.identity.application.UserService;
import kz.eventticketing.identity.domain.Role;
import kz.eventticketing.identity.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest({AuthController.class, UserController.class})
@ImportAutoConfiguration(CommonSecurityAutoConfiguration.class)
@Import({UserMapper.class, CommonExceptionHandler.class})
@TestPropertySource(properties = "JWT_SECRET=test-only-secret-with-at-least-32-bytes")
class IdentityControllerTest {

    private static final UUID ID = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    private static RequestPostProcessor as(String role) {
        return jwt().jwt(t -> t.subject(ID.toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static User user() {
        User user = User.register("a@demo.kz", "hash", "A", Role.USER);
        ReflectionTestUtils.setField(user, "id", ID);
        return user;
    }

    private static String registration(String role) {
        return """
                {"email": "a@demo.kz", "password": "secret-password", "fullName": "A", "role": "%s"}
                """.formatted(role);
    }

    @Test
    void registerIsPublicAndReturns201WithLocation() throws Exception {
        when(userService.register(any(), any(), any(), eq(Role.USER))).thenReturn(user());

        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registration("USER")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/users/" + ID))
                .andExpect(jsonPath("$.roles[0]").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void registeringAsAdminIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registration("ADMIN")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownRoleAndBrokenJsonAre400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registration("SUPERUSER")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void meNeedsAToken() throws Exception {
        mockMvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void meReturnsTheCallerFromTheTokenSubject() throws Exception {
        when(userService.get(ID)).thenReturn(user());

        mockMvc.perform(get("/api/v1/users/me").with(as("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("a@demo.kz"));
    }

    @Test
    void onlyAdminCanListAndReadUsers() throws Exception {
        mockMvc.perform(get("/api/v1/users").with(as("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/users/" + ID).with(as("ORGANISER"))).andExpect(status().isForbidden());

        when(userService.search(any(), any(), anyInt(), anyInt())).thenReturn(new PageImpl<>(List.of(user())));
        mockMvc.perform(get("/api/v1/users").with(as("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("a@demo.kz"));
    }

    @Test
    void badQueryParametersAre400() throws Exception {
        mockMvc.perform(get("/api/v1/users?role=NOPE").with(as("ADMIN"))).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/users?size=1000").with(as("ADMIN"))).andExpect(status().isBadRequest());
    }
}
