package ch.bbw.ticketmanagement;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** TicketClient ohne Netzwerk: die Antwort des Ticket-Endpunkts ist simuliert. */
class TicketClientTest {

    private TicketClient clientMitAntwort(HttpStatus status) {
        TicketClient client = new TicketClient();
        WebClient.Builder builder = WebClient.builder()
                .exchangeFunction(request -> Mono.just(ClientResponse.create(status).build()));
        ReflectionTestUtils.setField(client, "webClientBuilder", builder);
        return client;
    }

    @Test
    void status404WirdZuTicketNotFoundException() {
        StepVerifier.create(clientMitAntwort(HttpStatus.NOT_FOUND).getTicketById(99))
                .expectErrorSatisfies(ex -> org.assertj.core.api.Assertions.assertThat(ex)
                        .isInstanceOf(TicketNotFoundException.class)
                        .hasMessage("Ticket 99 nicht gefunden"))
                .verify();
    }

    @Test
    void status503BleibtEinAusfall() {
        StepVerifier.create(clientMitAntwort(HttpStatus.SERVICE_UNAVAILABLE).getTicketById(1))
                .expectError(WebClientResponseException.ServiceUnavailable.class)
                .verify();
    }
}
