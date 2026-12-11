package ch.bbw.ticketmanagement;

import ch.clip.trackzilla.common.PersonDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketRestControllerTest {

    @Mock
    private TicketClient ticketClient;

    @Mock
    private UserClient userClient;

    @InjectMocks
    private TicketRestController controller;

    @Test
    void getTicketLaedtDiePersonDesTicketsNichtDieTicketId() throws Exception {
        Ticket ticket = new Ticket("Sortieren nach Datum", "Die Benutzer brauchen das", 1, 2);
        ticket.setId(7);
        when(ticketClient.getTicketById(7)).thenReturn(Mono.just(ticket));
        when(userClient.getUserById(2)).thenReturn(Mono.just(new PersonDto(2, "Toya", "Stewart", "UX-Engineer")));

        StepVerifier.create(controller.getTicket(7))
                .expectNext(ticket)
                .verifyComplete();

        verify(userClient).getUserById(2);
        verify(userClient, never()).getUserById(7);
    }

    @Test
    void fehlerDesUserServiceWirdWeitergegeben() throws Exception {
        Ticket ticket = new Ticket("Titel", "Beschreibung", 1, 2);
        when(ticketClient.getTicketById(1)).thenReturn(Mono.just(ticket));
        when(userClient.getUserById(anyInt())).thenReturn(Mono.error(new IllegalStateException("user-management-service down")));

        // ohne Spring-AOP greift der Circuit Breaker hier nicht: der Fehler muss durchkommen
        StepVerifier.create(controller.getTicket(1))
                .expectErrorMessage("user-management-service down")
                .verify();
    }
}
