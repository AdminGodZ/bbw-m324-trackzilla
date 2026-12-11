package ch.clip.trackzilla.common;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Ticket, wie es zwischen den Services ausgetauscht wird.
 *
 * @param id            technische ID des Tickets
 * @param title         Kurztitel
 * @param description   Beschreibung
 * @param applicationId ID der betroffenen Applikation (ApplicationCatalog3)
 * @param personId      ID der zuständigen Person (UserManagement3)
 */
public record TicketDto(
        Integer id,
        @NotBlank String title,
        @NotBlank String description,
        @NotNull Integer applicationId,
        @NotNull Integer personId) {
}
