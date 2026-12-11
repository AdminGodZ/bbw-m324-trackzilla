package ch.bbw.bugtracker;

import ch.clip.trackzilla.common.PersonDto;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

@Entity
@Table(name = "app")
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "app_id")
    private Integer id;

    @Column(name = "app_name", nullable = false)
    private String name;

    @Column(length = 2000, nullable = false)
    private String description;
    @Column(name = "owner_id", nullable = false)
    private Integer owner_id;

    /** Besitzer der Applikation (gemeinsamer Datentyp aus trackzilla-common, wird nicht persistiert). */
    @Transient
    @JsonIgnore
    private PersonDto owner;

    public Application() {
    }

    public Application(String name, Integer owner_id,
                       String description) {
        this.id = id;
        this.name = name;
        this.owner_id = owner_id;
        this.description = description;
    }
    public Application(String name, Integer owner_id,
                       String description, String ownerName, String ownerRole) {
        this.id = id;
        this.name = name;
        this.owner_id = owner_id;
        this.description = description;
        this.owner = toPerson(owner_id, ownerName, ownerRole);
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getOwnerId() {
        return owner_id;
    }

    public void setOwnerId(Integer owner) {
        this.owner_id = owner;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {

        this.description = description;
    }

    @Override
    public String toString() {
        return "Application{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", owner=" + owner_id +
                ", ownerName='" + getOwnerName() + '\'' +
                ", description='" + description + '\'' +
                '}';
    }

    public PersonDto getOwner() {
        return owner;
    }

    public void setOwner(PersonDto owner) {
        this.owner = owner;
    }

    /** REST-Feld "ownerName" bleibt unverändert, kommt aber aus PersonDto. */
    public String getOwnerName() {
        return owner == null ? null : owner.fullName();
    }

    /** REST-Feld "ownerRole" bleibt unverändert, kommt aber aus PersonDto. */
    public String getOwnerRole() {
        return owner == null ? null : owner.role();
    }

    /** Baut aus "Vorname Nachname" ein PersonDto. */
    private static PersonDto toPerson(Integer id, String fullName, String role) {
        if (fullName == null) {
            return new PersonDto(id, null, null, role);
        }
        String[] parts = fullName.strip().split("\\s+", 2);
        return new PersonDto(id, parts[0], parts.length > 1 ? parts[1] : null, role);
    }
}
