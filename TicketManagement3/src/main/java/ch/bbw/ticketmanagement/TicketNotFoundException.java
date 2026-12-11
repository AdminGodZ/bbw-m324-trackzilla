package ch.bbw.ticketmanagement;

/** Ticket mit dieser ID gibt es nicht (führt zu HTTP 404). */
public class TicketNotFoundException extends RuntimeException {

    public TicketNotFoundException(Integer id) {
        super("Ticket " + id + " nicht gefunden");
    }
}
