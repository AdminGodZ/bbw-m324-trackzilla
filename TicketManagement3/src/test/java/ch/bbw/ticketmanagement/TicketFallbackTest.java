package ch.bbw.ticketmanagement;

import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit-Test ohne Spring: ruft die Fallback-Methode direkt auf und prüft das Ersatz-Ticket. */
class TicketFallbackTest {

    private final TicketRestController controller = new TicketRestController();

    @Test
    void fallbackLiefertErsatzTicketMitDerAngefragtenId() {
        StepVerifier.create(controller.getFallbackTicket(1, new IllegalStateException("user-management-service down")))
                .assertNext(ticket -> {
                    assertThat(ticket.getId()).isEqualTo(1);
                    assertThat(ticket.getTitle()).isEqualTo("Fallback Ticket");
                    assertThat(ticket.getDescription()).isEqualTo("Service temporarily unavailable");
                    assertThat(ticket.getPersonId()).isNull();
                })
                .verifyComplete();
    }

    @Test
    void unbekannteIdWirdNichtDurchDenFallbackVerdeckt() {
        StepVerifier.create(controller.getFallbackTicket(99, new TicketNotFoundException(99)))
                .expectError(TicketNotFoundException.class)
                .verify();
    }

    @Test
    void fallbackFunktioniertAuchBeiTimeout() {
        StepVerifier.create(controller.getFallbackTicket(42, new TimeoutException("2s überschritten")))
                .assertNext(ticket -> assertThat(ticket.getId()).isEqualTo(42))
                .verifyComplete();
    }
}
