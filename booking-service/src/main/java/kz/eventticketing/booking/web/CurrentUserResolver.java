package kz.eventticketing.booking.web;

import java.util.UUID;
import kz.eventticketing.booking.application.CurrentUser;
import org.springframework.security.core.Authentication;

/** Builds CurrentUser from the authenticated JWT. */
final class CurrentUserResolver {

    private CurrentUserResolver() {
    }

    static CurrentUser from(Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        // authentication.getName() is the JWT "sub" claim: the user's UUID issued by identity-service
        return new CurrentUser(UUID.fromString(authentication.getName()), admin);
    }
}
