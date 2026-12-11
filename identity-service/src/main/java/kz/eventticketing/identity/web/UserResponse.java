package kz.eventticketing.identity.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.identity.domain.Role;

public record UserResponse(UUID id, String email, String fullName, List<Role> roles, Instant createdAt) {
}
