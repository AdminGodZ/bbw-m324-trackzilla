package ch.clip.trackzilla.common;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Person, wie sie zwischen den Services ausgetauscht wird
 * (Quelle: UserManagement3, Konsument: ApplicationCatalog3, TicketManagement3).
 *
 * @param id        technische ID der Person
 * @param firstName Vorname
 * @param lastName  Nachname
 * @param role      Rolle, z. B. "Business - Owner" oder "SW-Engineer"
 * @param email     E-Mail-Adresse (optional, neu seit 1.1.0)
 */
public record PersonDto(
        Integer id,
        @NotBlank String firstName,
        @NotBlank String lastName,
        String role,
        @Email String email) {

    /**
     * Konstruktor aus Version 1.0.0 (ohne E-Mail). Bleibt erhalten, damit bestehender
     * Code weiter kompiliert: Das neue Feld ist damit eine abwärtskompatible Erweiterung (MINOR).
     *
     * @since 1.0.0
     */
    public PersonDto(Integer id, String firstName, String lastName, String role) {
        this(id, firstName, lastName, role, null);
    }

    /**
     * @return "Vorname Nachname", fehlende Teile werden weggelassen
     */
    public String fullName() {
        String first = firstName == null ? "" : firstName.strip();
        String last = lastName == null ? "" : lastName.strip();
        return (first + " " + last).strip();
    }
}
