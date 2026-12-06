# Abgleich: Vorlage `bugtracker25-after Eureka` und Aufgabe 14.3

Vergleich der Vorlage mit der Lernaufgabe *14.3 TrackZilla Maven-Artefakte CI/CD*.
Gelesen wurden nur POMs, Properties und Entities. Es wurde nichts gebaut oder verändert.

## Was passt

| Aufgabe sagt | Vorlage |
|---|---|
| eureka-server nicht im Parent | Der Parent hat nur 3 `<module>`-Einträge. |
| ApplicationCatalog3 hat einen anderen Parent | Es erbt direkt von `spring-boot-starter-parent`, groupId `ch.bbw`, artifactId `bugtracker`. Das ist dieselbe artifactId wie beim Parent. |
| Parent 3.1.5 gegen Module 3.3.3 | Stimmt. |
| Actuator doppelt deklariert | Stimmt, im Parent-`<dependencies>`. |
| Versionen hart codiert | h2 `2.3.232` in 3 Modulen. `3.3.3` bei `data-jpa` und `data-rest` in ApplicationCatalog3. `4.1.3` / `4.1.4` bei Eureka-Client und `spring-cloud-commons` in UserManagement3. `spring-cloud.version` steht in 3 Modulen einzeln. |
| `PersonDto` ersetzt ownerName/ownerRole | Beides ist als `@Transient` in `Application.java` vorhanden. |
| Ports und Namen für die Tabelle in Aufgabe 01 | Services: `server.port=0`. Eureka: 8761. Namen: `user-management-service`, `ticket-management-service`, `application-catalog-service`. |

## Abweichungen und Lücken

1. **Kein Git-Repository.** Für Aufgabe 02 (Branch `feature/parent-pom`) und Aufgabe 05 (Tag) braucht es zuerst `git init`.
2. **Unstimmigkeiten, die die Aufgabe nicht nennt:**
   - UserManagement3 hat keinen Spring-Cloud-BOM und keine `dependencyManagement`. Die Eureka-Version steht fest drin, mit einem Leerzeichen: `<version> 4.1.3</version>`.
   - Die groupId ist uneinheitlich: Parent und eureka-server haben `ch.clip`, die anderen `ch.bbw`. Die Aufgabe verlangt `ch.clip:trackzilla-common`.
   - Der Parent hat devtools, h2, data-jpa, hateoas und restdocs in `<dependencies>`. Mit eureka-server als Modul bekäme er alles. Das passt zur Aufgabe: Aufgabe 02 verlangt, Abhängigkeiten nicht im Parent zu halten, wenn eureka-server sie nicht braucht.
   - Der Parent hat ein asciidoctor-Plugin mit restdocs, das keines der Module nutzt. `spring-boot-maven-plugin` ist mit einem Builder-Image konfiguriert.
   - ApplicationCatalog3 hat Testcontainers-Abhängigkeiten. Die Tests brauchen Docker, was in der CI-Pipeline Probleme machen kann.
   - TicketManagement3 verwendet Lombok, das im Parent fehlt.
3. **`TicketDto` und `ErrorResponse` (Aufgabe 03) gibt es im Code nicht.** Die Aufgabe sagt „auslagern“, aber nur `PersonDto` hat eine Entsprechung (`Person` und die Owner-Felder). Die Klassen müssen neu geschrieben werden.
4. **Tests:** Es gibt nur die generierten `...ApplicationTests`. Die geforderten 2 JUnit-Tests für `PersonDto.fullName()` fehlen noch.
5. **Fehlende Teile für Aufgabe 06 bis Aufgabe 09:** kein `docs/`, keine Workflows, kein README (bis zu dieser Datei).
6. **Aufgabentext selbst:**
   - Das Classic-Token und `settings.xml` setzen voraus, dass jede Person ein eigenes GitHub-Repo anlegt. Das steht nicht in den Voraussetzungen.
   - Aufgabe 04: `cd TicketManagement3 && ../mvnw package` schlägt ohne vorheriges `install` fehl. Das ist gewollt, soll aber als Beobachtung dokumentiert werden.

## Vergleich mit `bugtracker25-loesung`

Die Lösung enthält `trackzilla-common`, `build.yml`, `release.yml`, ein README und im Workspace-Ordner `docs/` die Dokumente `Aufgabe-01.md` bis `Aufgabe-10.md`.
Mit Java 21 baut sie durch (`./mvnw -B verify`, alle Module und Tests grün). Mit Java 27 scheitert Lombok in `TicketManagement3`.
`release.yml` hat zusätzlich einen `verify`-Schritt, damit die Fat-JARs für das Release existieren.
Nicht geprüft: Deploy nach GitHub Packages und die Workflow-Läufe auf GitHub.
