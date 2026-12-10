package kz.eventticketing.identity.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Real HTTP, real security chain, real PostgreSQL with the Flyway seed users. */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class IdentityFlowTest {

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("JWT_SECRET", () -> "test-only-secret-with-at-least-32-bytes");
    }

    @Autowired
    private TestRestTemplate rest;

    private ResponseEntity<Map> register(String email, String role) {
        return rest.postForEntity("/api/v1/auth/register", Map.of(
                "email", email, "password", "secret-password", "fullName", "Test", "role", role), Map.class);
    }

    private String login(String email, String password) {
        ResponseEntity<Map> response = rest.postForEntity("/api/v1/auth/login",
                Map.of("email", email, "password", password), Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        return (String) response.getBody().get("accessToken");
    }

    private ResponseEntity<Map> call(HttpMethod method, String url, String token, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange(url, method, new HttpEntity<>(body, headers), Map.class);
    }

    @Test
    void registerLoginReadAndUpdateProfile() {
        assertEquals(HttpStatus.CREATED, register("flow@demo.kz", "ORGANISER").getStatusCode());
        assertEquals(HttpStatus.CONFLICT, register("FLOW@demo.kz", "USER").getStatusCode());

        String token = login("flow@demo.kz", "secret-password");
        Map<?, ?> me = call(HttpMethod.GET, "/api/v1/users/me", token, null).getBody();
        assertEquals(List.of("ORGANISER"), me.get("roles"));

        call(HttpMethod.PATCH, "/api/v1/users/me", token, Map.of("fullName", "Renamed"));
        assertEquals("Renamed", call(HttpMethod.GET, "/api/v1/users/me", token, null).getBody().get("fullName"));

        assertEquals(HttpStatus.FORBIDDEN,
                call(HttpMethod.GET, "/api/v1/users", token, null).getStatusCode());
    }

    @Test
    void seededDemoUsersHaveTheIdsOtherServicesExpect() {
        Map<String, String> expected = Map.of(
                "user", "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb",
                "organiser", "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
                "admin", "cccccccc-cccc-4ccc-8ccc-cccccccccccc");

        expected.forEach((name, id) -> {
            String token = login(name + "@demo.kz", name + "12345");
            assertEquals(id, call(HttpMethod.GET, "/api/v1/users/me", token, null).getBody().get("id"), name);
        });
    }

    /** "/" = same origin as the Swagger page, i.e. the gateway; the container hostname is unreachable. */
    @Test
    void apiDocsDoNotAdvertiseTheInternalHost() {
        Map<?, ?> docs = rest.getForObject("/v3/api-docs", Map.class);

        assertEquals("/", ((Map<?, ?>) ((List<?>) docs.get("servers")).get(0)).get("url"));
    }

    @Test
    void adminSearchesByEmailAndRole() {
        String admin = login("admin@demo.kz", "admin12345");

        Map<?, ?> all = call(HttpMethod.GET, "/api/v1/users", admin, null).getBody();
        assertTrue((Integer) all.get("totalElements") >= 3);

        Map<?, ?> filtered = call(HttpMethod.GET, "/api/v1/users?email=ORGAN&role=ORGANISER&size=1", admin, null)
                .getBody();
        List<?> content = (List<?>) filtered.get("content");
        assertEquals(1, content.size());
        assertEquals("organiser@demo.kz", ((Map<?, ?>) content.get(0)).get("email"));

        Map<?, ?> nobody = call(HttpMethod.GET, "/api/v1/users?email=_&role=USER", admin, null).getBody();
        assertEquals(0, nobody.get("totalElements"));
    }
}
