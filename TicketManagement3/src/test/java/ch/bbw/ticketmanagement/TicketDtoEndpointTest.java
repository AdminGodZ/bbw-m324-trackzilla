package ch.bbw.ticketmanagement;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/v1/tickets/{id}/dto: TicketDto aus trackzilla-common bzw. ErrorResponse bei unbekannter ID. */
@ExtendWith(MockitoExtension.class)
class TicketDtoEndpointTest {

    @Mock
    private TicketRepository ticketRepository;

    @InjectMocks
    private TicketRestController controller;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new RestExceptionHandler())
                .build();
    }

    @Test
    void liefertTicketAlsTicketDto() throws Exception {
        Ticket ticket = new Ticket("Sortieren nach Datum", "Die Benutzer brauchen das", 1, 2);
        ticket.setId(7);
        when(ticketRepository.findById(7)).thenReturn(Optional.of(ticket));

        mvc.perform(get("/api/v1/tickets/7/dto"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.title").value("Sortieren nach Datum"))
                .andExpect(jsonPath("$.applicationId").value(1))
                .andExpect(jsonPath("$.personId").value(2));
    }

    @Test
    void unbekannteIdLiefert404MitErrorResponse() throws Exception {
        when(ticketRepository.findById(99)).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/tickets/99/dto"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Ticket 99 nicht gefunden"))
                .andExpect(jsonPath("$.path").value("/api/v1/tickets/99/dto"))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
