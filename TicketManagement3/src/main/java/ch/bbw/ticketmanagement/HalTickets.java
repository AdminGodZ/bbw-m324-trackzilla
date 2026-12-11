package ch.bbw.ticketmanagement;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Antwort von Spring Data REST auf GET /tickets (HAL): {"_embedded":{"tickets":[...]}}. */
record HalTickets(@JsonProperty("_embedded") Embedded embedded) {

    record Embedded(List<Ticket> tickets) {
    }

    List<Ticket> tickets() {
        return embedded == null || embedded.tickets() == null ? List.of() : embedded.tickets();
    }
}
