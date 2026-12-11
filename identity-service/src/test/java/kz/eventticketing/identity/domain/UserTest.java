package kz.eventticketing.identity.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.eventticketing.common.error.BusinessRuleException;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UserTest {

    @Test
    void registersWithOneRoleAndNormalizedEmail() {
        User user = User.register("  New.User@Demo.KZ ", "hash", "New User", Role.ORGANISER);

        assertEquals("new.user@demo.kz", user.getEmail());
        assertEquals(Set.of(Role.ORGANISER), user.roles());
    }

    @Test
    void adminCannotBeSelfRegistered() {
        assertThrows(BusinessRuleException.class,
                () -> User.register("a@demo.kz", "hash", "A", Role.ADMIN));
    }
}
