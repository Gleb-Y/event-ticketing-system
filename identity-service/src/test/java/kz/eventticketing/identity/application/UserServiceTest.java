package kz.eventticketing.identity.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.eventticketing.common.error.BusinessRuleException;
import java.util.Optional;
import kz.eventticketing.identity.domain.Role;
import kz.eventticketing.identity.domain.User;
import kz.eventticketing.identity.persistence.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class UserServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final TokenIssuer tokens = mock(TokenIssuer.class);
    private final UserService service = new UserService(users, encoder, tokens);

    @Test
    void storesOnlyThePasswordHash() {
        when(users.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        User user = service.register("a@demo.kz", "secret-password", "A", Role.USER);

        assertEquals(true, encoder.matches("secret-password", user.getPasswordHash()));
    }

    @Test
    void duplicateEmailIsAConflict() {
        when(users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("users_email_key"));

        assertThrows(BusinessRuleException.class,
                () -> service.register("a@demo.kz", "secret-password", "A", Role.USER));
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSame401() {
        User user = User.register("a@demo.kz", encoder.encode("secret-password"), "A", Role.USER);
        when(users.findByEmail("a@demo.kz")).thenReturn(Optional.of(user));

        ResponseStatusException wrongPassword = assertThrows(ResponseStatusException.class,
                () -> service.login("a@demo.kz", "wrong-password"));
        ResponseStatusException unknownEmail = assertThrows(ResponseStatusException.class,
                () -> service.login("b@demo.kz", "secret-password"));

        assertEquals(HttpStatus.UNAUTHORIZED, wrongPassword.getStatusCode());
        assertEquals(wrongPassword.getReason(), unknownEmail.getReason());
    }
}
