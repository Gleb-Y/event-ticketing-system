package kz.eventticketing.gateway;

import com.eventticketing.common.security.JwtSecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfiguration {

    @Bean
    SecurityWebFilterChain gatewaySecurityFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(
                                "/actuator/health/**",
                                "/actuator/prometheus",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                "/identity/v3/api-docs",
                                "/identity/v3/api-docs/**",
                                "/booking/v3/api-docs",
                                "/booking/v3/api-docs/**",
                                "/event/v3/api-docs",
                                "/event/v3/api-docs/**",
                                "/payment/v3/api-docs",
                                "/payment/v3/api-docs/**",
                                "/api/v1/auth/**")
                        .permitAll()
                        .anyExchange()
                        .authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    ReactiveJwtDecoder jwtDecoder(@Value("${app.security.jwt-secret}") String secret) {
        return NimbusReactiveJwtDecoder.withSecretKey(JwtSecretKey.from(secret))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }
}
