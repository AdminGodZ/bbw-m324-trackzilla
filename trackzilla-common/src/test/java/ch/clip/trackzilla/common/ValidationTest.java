package ch.clip.trackzilla.common;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void gueltigesTicketHatKeineVerletzungen() {
        TicketDto ticket = new TicketDto(1, "Sortieren nach Datum", "Die Benutzer brauchen das", 1, 2);

        assertThat(validator.validate(ticket)).isEmpty();
    }

    @Test
    void ticketOhneTitelUndOhneApplikationIstUngueltig() {
        TicketDto ticket = new TicketDto(1, " ", "Beschreibung", null, 2);

        Set<ConstraintViolation<TicketDto>> violations = validator.validate(ticket);

        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("title", "applicationId");
    }

    @Test
    void personOhneNachnameIstUngueltig() {
        assertThat(validator.validate(new PersonDto(1, "Mary", "", "SW-Engineer")))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("lastName");
    }

    @Test
    void ungueltigeEmailIstUngueltig() {
        assertThat(validator.validate(new PersonDto(1, "Mary", "Richards", "SW-Engineer", "keine-mail")))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("email");
    }
}
