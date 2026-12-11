package ch.clip.trackzilla.common;

import jakarta.validation.constraints.NotBlank;

/**
 * Person, wie sie zwischen den Services ausgetauscht wird
 * (Quelle: UserManagement3, Konsument: ApplicationCatalog3, TicketManagement3).
 *
 * @param id        technische ID der Person
 * @param firstName Vorname
 * @param lastName  Nachname
 * @param role      Rolle, z. B. "Business - Owner" oder "SW-Engineer"
 */
public record PersonDto(
        Integer id,
        @NotBlank String firstName,
        @NotBlank String lastName,
        String role) {

    /**
     * @return "Vorname Nachname", fehlende Teile werden weggelassen
     */
    public String fullName() {
        String first = firstName == null ? "" : firstName.strip();
        String last = lastName == null ? "" : lastName.strip();
        return (first + " " + last).strip();
    }
}
