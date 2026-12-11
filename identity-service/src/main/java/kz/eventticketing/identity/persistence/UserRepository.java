package kz.eventticketing.identity.persistence;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import kz.eventticketing.identity.domain.Role;
import kz.eventticketing.identity.domain.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    /** locate() instead of LIKE: "%" and "_" typed into the filter are ordinary characters; "" matches all. */
    @Query("""
            select u from User u
            where locate(:email, u.email) > 0
              and exists (select 1 from UserRole r where r.user = u and r.role in :roles)
            """)
    Page<User> search(@Param("email") String email, @Param("roles") Collection<Role> roles, Pageable pageable);
}
