package kz.eventticketing.identity.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import kz.eventticketing.identity.application.UserService;
import kz.eventticketing.identity.domain.Role;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserService userService;
    private final UserMapper mapper;

    public UserController(UserService userService, UserMapper mapper) {
        this.userService = userService;
        this.mapper = mapper;
    }

    @Operation(summary = "My profile")
    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('USER', 'ORGANISER', 'ADMIN')")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(userService.get(UUID.fromString(jwt.getSubject())));
    }

    @Operation(summary = "Update my profile")
    @PatchMapping("/me")
    @PreAuthorize("hasAnyRole('USER', 'ORGANISER', 'ADMIN')")
    public UserResponse updateMe(@Valid @RequestBody UpdateProfileRequest request,
                                 @AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(userService.updateProfile(UUID.fromString(jwt.getSubject()), request.fullName()));
    }

    @Operation(summary = "Search users by email part and role, paged (ADMIN)")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<UserResponse> search(@RequestParam(required = false) String email,
                                             @RequestParam(required = false) Role role,
                                             @RequestParam(defaultValue = "0") @Min(0) int page,
                                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return mapper.toPage(userService.search(email, role, page, size));
    }

    @Operation(summary = "One user (ADMIN)")
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse get(@PathVariable UUID id) {
        return mapper.toResponse(userService.get(id));
    }
}
