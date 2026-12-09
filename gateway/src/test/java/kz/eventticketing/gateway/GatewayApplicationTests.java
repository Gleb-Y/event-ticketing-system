package kz.eventticketing.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayApplicationTests {

	@Autowired
	private WebTestClient webTestClient;

	@Test
	void contextLoads() {
	}

	@Test
	void protectedRoutesRejectMissingAndInvalidTokens() {
		webTestClient.get()
				.uri("/api/v1/events")
				.exchange()
				.expectStatus().isUnauthorized();

		webTestClient.get()
				.uri("/api/v1/events")
				.header("Authorization", "Bearer invalid.token.value")
				.exchange()
				.expectStatus().isUnauthorized();
	}

}
