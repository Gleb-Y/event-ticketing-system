package kz.eventticketing.identity.web;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.net.URI;
import kz.eventticketing.identity.application.AccessToken;
import kz.eventticketing.identity.application.UserService;
import kz.eventticketing.identity.domain.User;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The only endpoints that work without a token (permitted by path in common and in the gateway). */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UserService userService;
    private final UserMapper mapper;

    public AuthController(UserService userService, UserMapper mapper) {
        this.userService = userService;
        this.mapper = mapper;
    }

    @Operation(summary = "Register as USER or ORGANISER")
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request.email(), request.password(), request.fullName(), request.role());
        // relative: the client resolves it against the gateway, whatever host this service sees
        URI location = URI.create("/api/v1/users/" + user.getId());
        return ResponseEntity.created(location).body(mapper.toResponse(user));
    }

    @Operation(summary = "Log in and get a JWT access token")
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        AccessToken token = userService.login(request.email(), request.password());
        return new TokenResponse(token.value(), "Bearer", token.expiresInSeconds());
    }
}
