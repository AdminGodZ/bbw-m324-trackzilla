# Aufgabe 03 – Gemeinsames Submodul `trackzilla-common`

Branch: `feature/trackzilla-common`

![PR #3 auf GitHub: Library-Modul trackzilla-common, gemergt](img/a03-github-pr.png)

## Aufbau

| | |
| --- | --- |
| Koordinaten | `ch.clip:trackzilla-common:0.0.1-SNAPSHOT`, packaging `jar` |
| Paket | `ch.clip.trackzilla.common` |
| Klassen | `PersonDto` (id, firstName, lastName, role, `fullName()`), `TicketDto` (id, title, description, applicationId, personId), `ErrorResponse` (timestamp, status, error, message, path, Fabrik `of(…)`) |
| Abhängigkeiten | nur `jakarta.validation-api` mit Scope **provided** (Annotationen wie `@NotBlank`). Die Library braucht sie nur zum Kompilieren. Prüfen muss der Konsument mit einem eigenen Validator (z. B. `spring-boot-starter-validation`). Die TrackZilla-Services validieren die DTOs derzeit nicht. Fehlen die Annotationsklassen zur Laufzeit, ignoriert die JVM die Annotationen. |
| Test-Abhängigkeiten | `spring-boot-starter-test` (vom Parent), `hibernate-validator` und `tomcat-embed-el` (nur `test`) |
| Plugins | **kein** `spring-boot-maven-plugin`, also kein `repackage` |

`PersonDto` ersetzt die nachgebauten Felder `ownerName`/`ownerRole` im ApplicationCatalog3 (siehe Aufgabe 04). `TicketDto` entspricht der Entity `Ticket` aus TicketManagement3, `GET /api/v1/tickets/{id}/dto` im Ticket-Service liefert es (`Ticket.toDto()`). `ErrorResponse` ist neu und vereinheitlicht die Fehlerantworten: `GET /api/v1/persons/{id}` (UserManagement3) sowie `GET /api/v1/tickets/{id}/dto` und `GET /api/v1/tickets/{id}` (TicketManagement3) antworten bei einer unbekannten ID mit `404` und diesem Format, auch über das Gateway (siehe Aufgabe 04 und 12).

## Tests (JUnit 5)

7 Tests, alle grün:

- `PersonDtoTest`: `fullName()` verbindet Vor- und Nachnamen und ignoriert fehlende Teile und Leerzeichen. Records mit gleichen Werten sind gleich (`equals`/`hashCode`).
- `ValidationTest`: Ein gültiges Ticket hat keine Verletzungen. Ein Ticket ohne Titel und ohne Applikation ist ungültig, ebenso eine Person ohne Nachnamen.
- `ErrorResponseTest`: `of(…)` setzt alle Felder und den aktuellen Zeitpunkt.

## Install und Artefakt-Kontrolle

![install und JAR-Vergleich](img/a03-artefakt.png)

Im lokalen Repository `~/.m2/repository/ch/clip/trackzilla-common/0.0.1-SNAPSHOT/` liegen:

- `trackzilla-common-0.0.1-SNAPSHOT.jar`: das Artefakt
- `trackzilla-common-0.0.1-SNAPSHOT.pom`: die Metadaten mit den transitiven Abhängigkeiten
- `maven-metadata-local.xml`: welche Versionen lokal installiert sind und wann
- `_remote.repositories`: aus welchem Repository das Artefakt stammt. Nach `install` steht dort `>=` ohne Repository-ID, das Artefakt ist also lokal entstanden.

`jar tf` zeigt die korrekte Paketstruktur `ch/clip/trackzilla/common/*.class` direkt im Wurzelverzeichnis des JARs.

## Library-JAR und Fat-JAR im Vergleich

| | `trackzilla-common` | `UserManagement3` |
| --- | --- | --- |
| Grösse | 6.2 KB | 74 MB |
| Klassen liegen in | `ch/clip/...` (Wurzel) | `BOOT-INF/classes/ch/clip/...` |
| Abhängigkeiten | keine im JAR (stehen nur in der POM) | 129 JARs in `BOOT-INF/lib/` |
| `Main-Class` | keine | `org.springframework.boot.loader.launch.JarLauncher` |

Das Library-JAR enthält nur die eigenen Klassen im Wurzelverzeichnis, darum kann ein anderes Projekt sie direkt importieren, und Maven löst ihre Abhängigkeiten über die POM auf. Das Fat-JAR packt mit `repackage` die eigenen Klassen nach `BOOT-INF/classes` und alle Abhängigkeiten nach `BOOT-INF/lib` und startet über den `JarLauncher`. Es ist darum ein lauffähiges Programm (`java -jar`), aber keine Bibliothek, denn ein Konsument fände die Klassen unter `BOOT-INF/classes` nicht.

## Erweiterung: Records und JPMS

- Alle drei DTOs sind **Records** (Java 17): unveränderlich, mit `equals`/`hashCode`/`toString` und ohne Boilerplate. Jackson (de)serialisiert Records direkt.
- `module-info.java`: Modul `ch.clip.trackzilla.common`, `exports ch.clip.trackzilla.common`, `requires static jakarta.validation` (nur zur Compile-Zeit, passend zu `provided`). Maven kompiliert und testet damit auf dem *module path* (siehe Log: `Compiling … [… module-path]`).
- **Probleme von JPMS mit Spring Boot:**
  - Spring-Boot-Anwendungen laufen auf dem **Klassenpfad**. Der `JarLauncher` des Fat-JARs kennt keinen module path, also wird `module-info.class` im Service einfach ignoriert.
  - Viele Bibliotheken (auch Teile von Spring) sind nur *automatic modules* ohne echte `module-info`.
  - Spring und Hibernate arbeiten mit Reflection. Bei Entities oder Komponenten in einem Modul braucht es `opens …`, sonst gibt es eine `InaccessibleObjectException`.
  - *Split packages* (dasselbe Paket in zwei JARs) sind auf dem module path verboten.
  - Für eine reine DTO-Library mit öffentlichen Records ist JPMS unproblematisch. Für die Services selbst bringt es keinen Vorteil.

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a03-artefakt.txt`](logs/a03-artefakt.txt)
