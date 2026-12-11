// UserClient.java
package ch.bbw.ticketmanagement;

import ch.clip.trackzilla.common.PersonDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class UserClient {

    @Autowired
    private WebClient.Builder webClientBuilder;

    // Wenn keine Service-Registry vorhanden: "http://localhost:8081"
    // Mit LoadBalancer / Discovery: "http://user-management-service"
    private final String baseUrl = "http://user-management-service";

    public Flux<PersonDto> getAllUsers() {
        return webClientBuilder.build()
                .get()
                .uri(baseUrl + "/persons")
                .retrieve()
                .bodyToFlux(PersonDto.class);
    }

    public Mono<PersonDto> getUserById(Integer id) {
        return webClientBuilder.build()
                .get()
                .uri(baseUrl + "/persons/{id}", id)
                .retrieve()
                .bodyToMono(PersonDto.class);
    }
}
