package ch.clip.usermanagement;

import ch.clip.trackzilla.common.PersonDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Liefert Personen als PersonDto (trackzilla-common), also im gemeinsamen Format
 * aller Services. Die HAL-Endpunkte unter /persons (Spring Data REST) bleiben bestehen.
 */
@RestController
@RequestMapping("/api/v1/persons")
public class PersonController {

    private final PersonRepository personRepository;

    public PersonController(PersonRepository personRepository) {
        this.personRepository = personRepository;
    }

    @GetMapping
    public List<PersonDto> getPersons() {
        return personRepository.findAll().stream().map(Person::toDto).toList();
    }

    @GetMapping("/{id}")
    public PersonDto getPerson(@PathVariable Integer id) {
        return personRepository.findById(id)
                .map(Person::toDto)
                .orElseThrow(() -> new PersonNotFoundException(id));
    }
}
