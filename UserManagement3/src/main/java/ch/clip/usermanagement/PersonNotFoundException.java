package ch.clip.usermanagement;

public class PersonNotFoundException extends RuntimeException {

    public PersonNotFoundException(Integer id) {
        super("Person " + id + " existiert nicht");
    }
}
