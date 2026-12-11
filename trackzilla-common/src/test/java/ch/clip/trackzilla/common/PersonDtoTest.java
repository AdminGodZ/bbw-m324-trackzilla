package ch.clip.trackzilla.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PersonDtoTest {

    @Test
    void fullNameVerbindetVorUndNachname() {
        PersonDto person = new PersonDto(1, "Mary", "Richards", "SW-Engineer");

        assertThat(person.fullName()).isEqualTo("Mary Richards");
    }

    @Test
    void fullNameIgnoriertFehlendeTeileUndLeerzeichen() {
        assertThat(new PersonDto(2, " Toya ", null, "UX-Engineer").fullName()).isEqualTo("Toya");
        assertThat(new PersonDto(3, null, "Stone", null).fullName()).isEqualTo("Stone");
        assertThat(new PersonDto(4, null, null, null).fullName()).isEmpty();
    }

    @Test
    void recordsMitGleichenWertenSindGleich() {
        assertThat(new PersonDto(1, "Mary", "Richards", "SW-Engineer"))
                .isEqualTo(new PersonDto(1, "Mary", "Richards", "SW-Engineer"))
                .hasSameHashCodeAs(new PersonDto(1, "Mary", "Richards", "SW-Engineer"));
    }
}
