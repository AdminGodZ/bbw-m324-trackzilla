package ch.bbw.ticketmanagement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import reactor.core.publisher.Flux;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
class TicketServiceTest {

    @Autowired
    private TicketRepository ticketRepository;

    @Test
    public void testCircuitBreakerFallback() {
        // Simulate the ticket service being down and test the fallback method
        // You can use a mocking framework like Mockito to mock the WebClient behavior
        // For simplicity, we will just call the fallback method directly here
        TicketRestController controller = new TicketRestController();
        Throwable throwable = new RuntimeException("Service is down");
        Flux<Ticket> fallbackTickets = controller.getFallbackTicketsFlux(throwable);
        assertNotNull(fallbackTickets);
        assertEquals(1, fallbackTickets.count().block());
        assertEquals("Fallback ticket", fallbackTickets.blockFirst().getTitle());
    }

}
