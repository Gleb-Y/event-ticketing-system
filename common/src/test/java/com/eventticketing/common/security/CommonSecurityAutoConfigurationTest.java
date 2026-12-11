package com.eventticketing.common.security;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class CommonSecurityAutoConfigurationTest {

    @Test
    void mapsRolesClaimToRoleAuthorities() {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "HS256")
                .subject("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa")
                .claim("roles", List.of("ORGANISER"))
                .build();

        List<String> authorities = new CommonSecurityAutoConfiguration()
                .commonJwtAuthenticationConverter()
                .convert(jwt)
                .getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        assertTrue(authorities.contains("ROLE_ORGANISER"), authorities.toString());
    }
}
