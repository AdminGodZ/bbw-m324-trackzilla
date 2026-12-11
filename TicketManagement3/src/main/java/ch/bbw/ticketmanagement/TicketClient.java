package ch.bbw.ticketmanagement;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Liest ein Ticket über Eureka/LoadBalancer aus dem Spring-Data-REST-Endpunkt /tickets/{id}. */
@Service
public class TicketClient {

    @Autowired
    private WebClient.Builder webClientBuilder;

    private final String baseUrl = "http://ticket-management-service";

    public Mono<Ticket> getTicketById(Integer id) {
        return webClientBuilder.build()
                .get()
                .uri(baseUrl + "/tickets/{id}", id)
                .retrieve()
                // 404 von Spring Data REST: das Ticket gibt es nicht, der Service ist aber erreichbar
                .onStatus(status -> status.value() == 404, response -> Mono.error(new TicketNotFoundException(id)))
                .bodyToMono(Ticket.class)
                // Spring Data REST liefert die ID nicht im JSON-Body mit
                .doOnNext(ticket -> ticket.setId(id));
    }
}
