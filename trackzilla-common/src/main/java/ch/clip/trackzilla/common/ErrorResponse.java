package ch.clip.trackzilla.common;

import java.time.Instant;

/**
 * Einheitliche Fehlerantwort aller TrackZilla-Services.
 *
 * @param timestamp Zeitpunkt des Fehlers (UTC)
 * @param status    HTTP-Statuscode, z. B. 404
 * @param error     HTTP-Statustext, z. B. "Not Found"
 * @param message   verständliche Fehlermeldung
 * @param path      aufgerufener Pfad, z. B. "/tickets/99"
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path) {

    /** Erstellt eine Fehlerantwort mit dem aktuellen Zeitpunkt. */
    public static ErrorResponse of(int status, String error, String message, String path) {
        return new ErrorResponse(Instant.now(), status, error, message, path);
    }
}
