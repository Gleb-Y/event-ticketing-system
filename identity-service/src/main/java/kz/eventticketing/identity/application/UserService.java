package kz.eventticketing.identity.application;

import com.eventticketing.common.error.BusinessRuleException;
import com.eventticketing.common.error.NotFoundException;
import java.util.EnumSet;
import java.util.UUID;
import kz.eventticketing.identity.domain.Role;
import kz.eventticketing.identity.domain.User;
import kz.eventticketing.identity.persistence.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenIssuer tokenIssuer;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, TokenIssuer tokenIssuer) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenIssuer = tokenIssuer;
    }

    public User register(String email, String password, String fullName, Role role) {
        User user = User.register(email, passwordEncoder.encode(password), fullName, role);
        try {
            // the unique constraint is the check: it also holds for two simultaneous registrations
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new BusinessRuleException("Email is already registered");
        }
    }

    public AccessToken login(String email, String password) {
        return users.findByEmail(User.normalizeEmail(email))
                .filter(user -> passwordEncoder.matches(password, user.getPasswordHash()))
                .map(tokenIssuer::issue)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
    }

    @Transactional(readOnly = true)
    public User get(UUID id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
    }

    @Transactional
    public User updateProfile(UUID id, String fullName) {
        User user = get(id);
        user.rename(fullName);
        return user;
    }

    @Transactional(readOnly = true)
    public Page<User> search(String email, Role role, int page, int size) {
        return users.search(
                email == null ? "" : User.normalizeEmail(email),
                role == null ? EnumSet.allOf(Role.class) : EnumSet.of(role),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
    }
}
