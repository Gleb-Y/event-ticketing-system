package kz.eventticketing.gateway;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

// a real server: CORS compares the Origin with the request's scheme and host, which a mock request lacks
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewaySecurityTest {

    private static final String ALLOWED_ORIGIN = "http://localhost:3000";

    @Autowired
    private WebTestClient client;

    @Autowired
    private RouteLocator routes;

    @Test
    void routesUserEndpointsToIdentityService() {
        for (String path : new String[] {"/api/v1/users", "/api/v1/users/me", "/api/v1/auth/login"}) {
            MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path));
            Boolean matched = routes.getRoutes()
                    .filter(route -> route.getId().equals("identity-service"))
                    .concatMap(route -> Mono.from(route.getPredicate().apply(exchange)))
                    .blockFirst();
            assertTrue(Boolean.TRUE.equals(matched), path);
        }
    }

    @Test
    void answersPreflightFromTheAllowedOriginWithoutToken() {
        client.options().uri("/api/v1/bookings")
                .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization,Content-Type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED_ORIGIN);
    }

    @Test
    void rejectsPreflightFromAnotherOrigin() {
        client.options().uri("/api/v1/bookings")
                .header(HttpHeaders.ORIGIN, "http://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange()
                .expectStatus().isForbidden();
    }
}
