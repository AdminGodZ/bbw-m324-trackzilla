package ch.clip.api_gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Ticket-Service nicht erreichbar (keine Instanz bekannt): Die Route mit CircuitBreaker-Filter
 * leitet auf /fallback/tickets weiter, die Route ohne Filter liefert den rohen Fehler.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "eureka.client.enabled=false"
})
class GatewayCircuitBreakerTest {

    @Autowired
    private WebTestClient client;

    @Test
    void routeMitCircuitBreakerLiefertDenFallbackDesGateways() {
        client.get().uri("/api/v1/tickets/1").exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.source").isEqualTo("api-gateway fallback")
                .jsonPath("$.error").isEqualTo("ticket-management-service ist nicht erreichbar")
                .jsonPath("$.cause").isNotEmpty();
    }

    @Test
    void routeOhneCircuitBreakerLiefertDenRohenFehler() {
        client.get().uri("/tickets/1").exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.source").doesNotExist();
    }
}
