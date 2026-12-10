package kz.eventticketing.booking.application;

import java.util.UUID;

/** Who is calling: id from the JWT "sub" claim and whether the caller has ROLE_ADMIN. */
public record CurrentUser(UUID id, boolean admin) {
}
