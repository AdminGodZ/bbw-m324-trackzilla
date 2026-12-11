package ch.bbw.ticketmanagement;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.client.circuitbreaker.ReactiveCircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.ReactiveCircuitBreakerFactory;
import ch.clip.trackzilla.common.TicketDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Log4j2
public class TicketRestController {
    // add a TicketRepository to the controller (for accessing the database)
    @Autowired
    private TicketRepository ticketRepository;
    // add a WebClient builder reactive to the controller (for calling other services with WebClient)
    // add a FeignClient to the controller (for calling other services with FeignClient)
    // @Autowired
    // private TicketClient ticketClient;
    // add a ReactiveCircuitBreakerFactory to the controller (for circuit breaker)


    @Autowired
    private WebClient.Builder webClientBuilder;


    @Autowired
    private UserClient userClient;

    @Autowired
    private TicketClient ticketClient;


    // so the full route is /api/v1/tickets
    @RequestMapping("/tickets")
    @CircuitBreaker(name = "ticket-service-cb", fallbackMethod = "getFallbackTicketsFlux")
    public Flux<Ticket> getTickets() {
        log.info("Calling User Service to get all users");
        userClient.getAllUsers().subscribe(user -> log.info("User: " + user));
        log.info("Getting all tickets");
            // call the ticket service with WebClient, why localhost:8080? Because the ticket service is running on port 8080
        // why this dosent work: return webClientBuilder.build().get().uri("http://ticket-management-service/api/v1/tickets").retrieve().bodyToFlux(Ticket.class);
        // because we dont have a service registry like eureka or consul, so we have to use the direct url with localhost and port
        // we have a registry like Eureka or Consul, we could use the service name like this: "http://ticket-management-service/api/v1/tickets"
        // Spring Data REST antwortet im HAL-Format: {"_embedded":{"tickets":[...]}}
        return webClientBuilder.build()
                        .get()
                        .uri("http://ticket-management-service/tickets")
                        .retrieve()
                        .bodyToMono(HalTickets.class)
                        .flatMapIterable(HalTickets::tickets);
//         return (Flux<Ticket>) ticketRepository.findAll();
    }


    @RequestMapping("/tickets/{id}")
    @CircuitBreaker(name = "ticket-service-cb", fallbackMethod = "getFallbackTicket")
    @TimeLimiter(name = "ticket-service-cb") // ohne diese Annotation wirkt timeoutDuration=2s nicht
    public Mono<Ticket> getTicket(@PathVariable Integer id) throws InterruptedException {
        log.info("Calling Ticket Service to get ticket with id: {}", id);

        // Fix 1.0.1: zuerst das Ticket laden, dann die zuständige Person über ticket.personId
        // (vorher wurde fälschlicherweise die Ticket-ID als Personen-ID verwendet)
        return ticketClient.getTicketById(id)
                .flatMap(ticket -> userClient.getUserById(ticket.getPersonId())
                        .doOnNext(user -> log.info("User: {}", user))
                        .thenReturn(ticket));
    }

    @RequestMapping("/tickets-slow/{id}")
    @CircuitBreaker(name = "ticket-service-cb", fallbackMethod = "getFallbackTicket")
    @TimeLimiter(name = "ticket-service-cb")
    public Mono<Ticket> getTicketSlow(@PathVariable Integer id) throws InterruptedException {
        // Reaktive Verzögerung von 5 Sekunden (länger als timeout von 2s)
        return Mono.delay(Duration.ofSeconds(5))
                .then(userClient.getUserById(id)
                        .doOnNext(user -> log.info("User: {}", user)))
                .then(webClientBuilder.build()
                        .get()
                        .uri("http://ticket-management-service/tickets/{id}", id)
                        .retrieve()
                        .bodyToMono(Ticket.class));
    }

    // fallback method
    public Flux<Ticket> getFallbackTicketsFlux(Throwable throwable) {
        log.error("Ticket service is down: {}", throwable.getMessage());
        return Flux.just(new Ticket("Fallback ticket", "This is a fallback ticket", 1, 1));
    }
    // Fallback-Methode: Parameter Throwable statt Exception, sonst findet Resilience4j sie nicht für alle Fehler
    public Mono<Ticket> getFallbackTicket(Integer id, Throwable ex) {
        log.warn("Fallback triggered for ticket id: {} due to: {}", id, ex.getMessage());
        Ticket fallbackTicket = new Ticket();
        fallbackTicket.setId(id);
        fallbackTicket.setTitle("Fallback Ticket");
        fallbackTicket.setDescription("Service temporarily unavailable");
        return Mono.just(fallbackTicket);
    }
    /**
     * Ticket direkt aus der eigenen Datenbank, im gemeinsamen Format {@link TicketDto}.
     * Unbekannte ID: 404 mit {@link ch.clip.trackzilla.common.ErrorResponse} (siehe RestExceptionHandler).
     */
    @GetMapping("/{id}")
    public TicketDto getOneTicket(@PathVariable Integer id) {
        log.info("Getting ticket with id {}", id);
        return ticketRepository.findById(id)
                .map(Ticket::toDto)
                .orElseThrow(() -> new TicketNotFoundException(id));
    }

}
