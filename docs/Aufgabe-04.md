# Aufgabe 04 – Artefakt in die Microservices einbinden

Branch: `feature/common-einbinden`

![PR #4 auf GitHub: Library in die drei Services eingebunden, gemergt](img/a04-github-pr.png)

## Einbindung

Die Version steht **nur im Parent**:

```xml
<!-- pom.xml (Parent) -->
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>ch.clip</groupId>
      <artifactId>trackzilla-common</artifactId>
      <version>${project.version}</version>
    </dependency>
    …
```

Die Services referenzieren die Library ohne Version:

```xml
<!-- UserManagement3, TicketManagement3, ApplicationCatalog3 -->
<dependency>
  <groupId>ch.clip</groupId>
  <artifactId>trackzilla-common</artifactId>
</dependency>
```

| Service | Nutzung von `trackzilla-common` |
| --- | --- |
| ApplicationCatalog3 | `ownerName`/`ownerRole` sind durch ein `@Transient PersonDto owner` ersetzt. Die Getter `getOwnerName()` (= `owner.fullName()`) und `getOwnerRole()` liefern die REST-Felder wie bisher. `owner` selbst ist mit `@JsonIgnore` versteckt. |
| TicketManagement3 | Die eigene Klasse `User` ist gelöscht. `UserClient` liest Personen direkt als `PersonDto`. Nachtrag (PR #30, Pfad seit PR #31): `GET /api/v1/tickets/{id}/dto` liefert das Ticket als `TicketDto` (`Ticket.toDto()`), eine unbekannte ID `404` mit `ErrorResponse`. Der Pfad liegt unter der Gateway-Route `/api/v1/tickets/**`. Tests: `TicketDtoEndpointTest`, live über das Gateway geprüft in [Aufgabe 12](Aufgabe-12.md) (`logs/a12-actuator-freigabe.txt`). |
| UserManagement3 | `Person.toDto()` und neuer Endpunkt `GET /api/v1/persons/{id}`, der `PersonDto` liefert. Eine unbekannte ID liefert `404` mit einer `ErrorResponse`. |

## Verhalten bleibt gleich (ApplicationCatalog3)

Die Antworten von `GET /applications` und `GET /applications/1` habe ich vor und nach dem Umbau gespeichert und mit `diff` verglichen: **byte-identisch**. Beleg (Stand vor PR #4 und Merge von PR #4, nacheinander auf demselben Port, weil die HAL-Links den Port enthalten):

![Vergleich vorher und nachher](img/a04-diff.png)

```json
{
  "name" : "Bug Tracker",
  "description" : "An app to track defects.",
  "ownerName" : null,
  "ownerRole" : null,
  "ownerId" : 1,
  "_links" : { … }
}
```

Beobachtung: `ownerName`/`ownerRole` sind schon in der Vorlage `null`, weil `@Transient`-Felder nicht in der Datenbank landen. Nach dem Laden aus H2 sind sie leer. Das Verhalten ist bewusst gleich geblieben. Der Test `ApplicationOwnerTest` sichert die Abbildung auf `PersonDto` und die Form der REST-Antwort ab.

Neue Endpunkte in UserManagement3 (laufender Service), Tests: `PersonControllerTest`:

```text
GET /api/v1/persons/1   -> {"id":1,"firstName":"Mary","lastName":"Richards","role":"SW-Engineer"}
GET /api/v1/persons/99  -> 404 {"timestamp":"2026-12-11T12:18:47.810791Z","status":404,"error":"Not Found",
                                "message":"Person 99 existiert nicht","path":"/api/v1/persons/99"}
```

## Eureka-Dashboard

Eureka und die drei Services gestartet (`java -jar …`). Alle drei sind registriert (Status UP, zufällige Ports dank `server.port=0`):

![Eureka-Dashboard](img/a04-eureka-dashboard.png)

## Build-Reihenfolge im Reactor

![Reactor-Reihenfolge](img/a04-reihenfolge.png)

- Maven baut **trackzilla → trackzilla-common → eureka-server → UserManagement3 → TicketManagement3 → ApplicationCatalog3 → api-gateway**.
- `trackzilla-common` steht vor den Services, weil sie davon abhängen. Der Reactor sortiert die Module topologisch nach ihren Abhängigkeiten (Parent und Dependencies), damit jedes Modul die bereits gebauten JARs seiner Abhängigkeiten nutzen kann.
- **Test:** `trackzilla-common` in `<modules>` ans Ende verschoben. Die Library rutscht nur hinter eureka-server, das nicht von ihr abhängt, bleibt aber vor allen Services. Die `<modules>`-Reihenfolge ist nur der Startwert, die Abhängigkeiten haben Vorrang.

## Einzelnes Modul ohne Reactor bauen

![Modul ohne Reactor](img/a04-ohne-reactor.png)

`cd TicketManagement3 && ../mvnw package` funktioniert **nicht** ohne vorheriges `install`. Ohne Reactor sucht Maven `trackzilla-common` im lokalen Repository `~/.m2` (und danach in Maven Central) und findet es nicht.

Wichtige Zusatzbeobachtung: Auch `install` **nur** der Library reicht nicht. Die POM von `trackzilla-common` verweist auf den Parent `ch.clip:bugtracker`. Ein Konsument liest diesen Parent aus dem Repository, nicht über `relativePath`. Erst `-pl trackzilla-common -am install` installiert Parent und Library zusammen, dann klappt der Einzelbuild. Darum deployt auch die Pipeline in Aufgabe 09 mit `-am`.

## Scopes anhand der TrackZilla-Dependencies

| Scope | Beispiel in TrackZilla | Bedeutung |
| --- | --- | --- |
| `compile` (Standard) | `trackzilla-common`, `spring-boot-starter-data-jpa` | zum Kompilieren, Testen und zur Laufzeit nötig, wird transitiv weitergegeben und landet im Fat-JAR |
| `provided` | `jakarta.validation-api` in trackzilla-common, `lombok` in TicketManagement3 | nur zum Kompilieren und Testen, wird nicht transitiv weitergegeben und landet nie im Library-JAR. Die Annotationen der Validation-API braucht nur, wer validiert (die Services tun es nicht), Lombok erzeugt Code zur Compile-Zeit. **Achtung:** `repackage` von Spring Boot packt `provided` trotzdem ins Fat-JAR. Darum schliesst TicketManagement3 Lombok im `spring-boot-maven-plugin` aus (`<excludes>`), nachgeprüft mit `unzip -l`: kein `lombok-*.jar` mehr in `BOOT-INF/lib`. |
| `runtime` | `h2`, `spring-boot-devtools` | nicht zum Kompilieren (Code nutzt nur JDBC/JPA-Schnittstellen), aber zur Laufzeit im Classpath. `h2` liegt im Fat-JAR, `spring-boot-devtools` nicht: `repackage` lässt Devtools standardmässig weg, sie sind nur für die Entwicklung gedacht. |
| `test` | `spring-boot-starter-test`, `hibernate-validator` in trackzilla-common | nur für `src/test`, nie im Artefakt |

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a04-diff.txt`](logs/a04-diff.txt), [`a04-ohne-reactor.txt`](logs/a04-ohne-reactor.txt), [`a04-reihenfolge.txt`](logs/a04-reihenfolge.txt)
