package ch.bbw.ticketmanagement;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WebClientConfig {

    @Bean
    @LoadBalanced // aktivieren, wenn Service-Discovery (Eureka/Consul) und Spring Cloud LoadBalancer genutzt werden
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }
}
