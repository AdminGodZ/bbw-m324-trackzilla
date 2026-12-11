/**
 * JPMS-Modul der TrackZilla-Library. Auf dem Klassenpfad (Spring Boot) wird diese Datei ignoriert.
 */
module ch.clip.trackzilla.common {
    // nur zur Compile-Zeit nötig (Scope provided)
    requires static jakarta.validation;

    exports ch.clip.trackzilla.common;
}
