package ch.clip.trackzilla.common;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorResponseTest {

    @Test
    void ofSetztAlleFelderUndDenAktuellenZeitpunkt() {
        Instant vorher = Instant.now();

        ErrorResponse error = ErrorResponse.of(404, "Not Found", "Ticket 99 existiert nicht", "/tickets/99");

        assertThat(error.status()).isEqualTo(404);
        assertThat(error.error()).isEqualTo("Not Found");
        assertThat(error.message()).isEqualTo("Ticket 99 existiert nicht");
        assertThat(error.path()).isEqualTo("/tickets/99");
        assertThat(error.timestamp()).isBetween(vorher, Instant.now());
    }
}
