package kz.eventticketing.identity.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.eventticketing.common.security.JwtSecretKey;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import kz.eventticketing.identity.config.JwtProperties;
import kz.eventticketing.identity.domain.Role;
import kz.eventticketing.identity.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class TokenIssuerTest {

    private static final String SECRET = "test-only-secret-with-at-least-32-bytes";

    @Test
    void issuesATokenTheOtherServicesCanRead() {
        User user = User.register("a@demo.kz", "hash", "A", Role.USER);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(user, "id", id);
        TokenIssuer issuer = new TokenIssuer(
                new NimbusJwtEncoder(new ImmutableSecret<>(JwtSecretKey.from(SECRET))),
                new JwtProperties(Duration.ofHours(1)));

        AccessToken token = issuer.issue(user);

        Jwt jwt = NimbusJwtDecoder.withSecretKey(JwtSecretKey.from(SECRET))
                .macAlgorithm(MacAlgorithm.HS256).build()
                .decode(token.value());
        assertEquals(id.toString(), jwt.getSubject());
        assertEquals(List.of("USER"), jwt.getClaimAsStringList("roles"));
        assertEquals(Duration.ofHours(1), Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
        assertEquals(3600, token.expiresInSeconds());
    }
}
