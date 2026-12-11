package ch.clip.api_gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prüft die echten Routen aus application.yml ohne Eureka: Ein Stub-Server spielt die drei Services.
 * Der SimpleDiscoveryClient löst die lb://-Namen auf den Stub auf, so wie es sonst Eureka tut.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "eureka.client.enabled=false"
})
class GatewayRoutesTest {

    /** zuletzt empfangene Anfrage pro Service: Pfad und Header X-Gateway */
    private static final Map<String, String[]> LAST_REQUEST = new ConcurrentHashMap<>();
    private static final HttpServer STUB = startStub();

    @Autowired
    private WebTestClient client;

    private static HttpServer startStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                String header = exchange.getRequestHeaders().getFirst("X-Gateway");
                LAST_REQUEST.put("last", new String[]{path, header});
                byte[] body = ("stub:" + path).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        String uri = "http://localhost:" + STUB.getAddress().getPort();
        for (String service : new String[]{"ticket-management-service", "user-management-service", "application-catalog-service"}) {
            registry.add("spring.cloud.discovery.client.simple.instances." + service + "[0].uri", () -> uri);
        }
    }

    @AfterAll
    static void stopStub() {
        STUB.stop(0);
    }

    @BeforeEach
    void reset() {
        LAST_REQUEST.clear();
    }

    @Test
    void routenLeitenAufDieServicesWeiter() {
        for (String path : new String[]{"/tickets", "/tickets/1", "/api/v1/tickets/1", "/persons/2", "/api/v1/persons/2", "/applications"}) {
            client.get().uri(path).exchange()
                    .expectStatus().isOk()
                    .expectBody(String.class).isEqualTo("stub:" + path);
            assertThat(LAST_REQUEST.get("last")[0]).isEqualTo(path);
        }
    }

    @Test
    void addRequestHeaderSetztXGateway() {
        client.get().uri("/persons/1").exchange().expectStatus().isOk();
        assertThat(LAST_REQUEST.get("last")[1]).isEqualTo("trackzilla-api-gateway");
    }

    @Test
    void rewritePathErgaenztDieInterneApiVersion() {
        client.get().uri("/api/tickets/1").exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("stub:/api/v1/tickets/1");
        client.get().uri("/api/tickets").exchange()
                .expectBody(String.class).isEqualTo("stub:/api/v1/tickets");
    }

    @Test
    void unbekanntePfadeGebenNotFound() {
        client.get().uri("/unbekannt").exchange().expectStatus().isNotFound();
        assertThat(LAST_REQUEST).isEmpty();
    }
}
