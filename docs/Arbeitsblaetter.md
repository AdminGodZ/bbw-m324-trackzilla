# Arbeitsblätter 14.3: Schemata und Orte zuordnen

Ausgefüllte Folien (Antworten in Blau), direkt in den Vorlagen eingetragen:

- [`arbeitsblaetter/14.3.9_…_Arbeitsblatt_geloest_Schemata.pptx`](arbeitsblaetter/14.3.9_TrackZillaMavenArtefakteCICD_Arbeitsblatt_geloest_Schemata.pptx)
- [`arbeitsblaetter/14.3.11_…_Arbeitsblatt_geloest_OrteZuordnen.pptx`](arbeitsblaetter/14.3.11_TrackZillaMavenArtefakteCICD_Arbeitsblatt_geloest_OrteZuordnen.pptx)

## Arbeitsblatt «Schemata ausfüllen»

![Arbeitsblatt Schemata, gelöst](img/arbeitsblatt-schemata.png)

| Aufgabe | Feld | Antwort | Begründung (Bezug zu TrackZilla) |
| --- | --- | --- | --- |
| 1 Vom git tag zum Artefakt | 1 | `git push` | Der Tag entsteht lokal und kommt erst mit `git push origin v1.0.1` auf GitHub ([Aufgabe 09](Aufgabe-09.md)). |
| | 2 | GitHub Runner | Der Tag löst `release.yml` aus. Der Job läuft auf einem `ubuntu-latest`-Runner. |
| | 3 | `mvn deploy` | `./mvnw -pl trackzilla-common -am deploy` im Runner |
| | 4 | GitHub Packages | Ziel des Deploys. Fremde Konsumenten wie `trackzilla-reporting` laden die Library von dort, die TrackZilla-Services bauen sie im Reactor mit. |
| 2 build.yml und release.yml | 1 | push / Pull Request | Trigger von `build.yml`. Es wird nur geprüft, nichts veröffentlicht ([Aufgabe 08](Aufgabe-08.md)). |
| | 2 | Tag v* | Trigger von `release.yml`, danach `versions:set` mit `${GITHUB_REF_NAME#v}` |
| | 3 | GitHub Packages | Ziel von `deploy` |
| 3 Zugangsdaten | 1 | `~/.m2/settings.xml` | Lokal: Server `github` mit eigenem Token (PAT, `write:packages`) ([Aufgabe 06](Aufgabe-06.md)) |
| | 2 | `GITHUB_TOKEN` | Im Runner: automatisches Token, Rechte über `permissions: packages: write`. setup-java schreibt daraus die `settings.xml`. |
| | 3 | GitHub Packages | Beide Wege schreiben ins selbe Repository, die Server-ID heisst überall `github`. |
| 4 Anfrage zur Laufzeit | 1 | api-gateway | Einziger Eingang auf Port 8080 ([Aufgabe 11](Aufgabe-11.md)) |
| | 2 | eureka-server | Das Gateway sucht dort den Namen `ticket-management-service` und erhält Host und zufälligen Port. |
| | 3 | Circuit Breaker | `ticket-service-cb` vor `getTicket()`: CLOSED leitet weiter, OPEN geht direkt zum Fallback ([Aufgabe 12](Aufgabe-12.md)). |
| | 4 | Fallback | `getFallbackTicket(id, Throwable)` liefert das Ersatz-Ticket |

**Aufgabe 5: Was läuft wo?**

| Schritt | Lokal | GitHub Runner | GitHub Packages | Laufende Services |
| --- | :---: | :---: | :---: | :---: |
| `git tag v1.2.0` setzen und pushen | ✔ | | | |
| `./mvnw -B verify` (Build und Tests) | ✔ | ✔ | | |
| Version aus dem Tag ableiten | | ✔ | | |
| trackzilla-common veröffentlichen | | ✔ | | |
| `trackzilla-common-1.2.0.jar` liegt | | | ✔ | |
| `lb://` löst den Service-Namen auf | | | | ✔ |
| Circuit Breaker wertet Fehlerrate aus | | | | ✔ |

Veröffentlicht wird im Release-Ablauf nur auf dem Runner (`deploy` in `release.yml`). Ein manueller Deploy von lokal ist zwar möglich (so entstand `1.0.0` in Aufgabe 06), gehört aber nicht zu diesem Ablauf. Nach einem Download liegt das JAR beim Konsumenten zusätzlich als Kopie in `~/.m2/repository`, die veröffentlichte Version liegt aber in GitHub Packages.

## Arbeitsblatt «Orte zuordnen»

![Arbeitsblatt Orte zuordnen, gelöst](img/arbeitsblatt-orte-zuordnen.png)

| Folie | Nr. | Frage | Antwort | Begründung |
| --- | --- | --- | --- | --- |
| build.yml | 1 | Wer löst den Workflow aus? | GitHub | Den Workflow startet GitHub, sobald das Push- oder Pull-Request-Event im Repository eintrifft (`on: push`). Lokal entsteht nur der `git push`, der Auslöser des Workflows ist das Event auf GitHub. |
| | 2 | Wo läuft der Job? | Runner | `runs-on: ubuntu-latest` |
| | 3 | Wo werden Build und Tests ausgeführt? | Runner | `./mvnw -B verify` ist ein Schritt des Jobs. |
| release.yml | 1 | Wo wird der Tag v1.2.0 angelegt? | Lokal | `git tag -a v1.2.0`, danach `git push origin v1.2.0` |
| | 2 | Wo wird die Version aus dem Tag gesetzt? | Runner | `versions:set` im Job, nicht im Repository: Der Commit behält seine SNAPSHOT-Version. |
| | 3 | Wohin geht das Artefakt von deploy? | GitHub Packages | `distributionManagement` mit `maven.pkg.github.com/AdminGodZ/bbw-m324-trackzilla` |
| Gateway-Route | 1 | Wer kennt die aktuellen Instanzen und Ports? (`lb://…`) | Eureka | Die Services melden sich mit `server.port=0` auf einem zufälligen Port an. |
| | 2 | Wer prüft, ob der Pfad zur Route passt? (`Path=/tickets/**`) | Gateway | Predicate der Route |
| | 3 | Wer läuft unter dieser Adresse? (`localhost:8761/eureka`) | Eureka | `defaultZone` des Eureka-Clients |
| Circuit Breaker | 1 | In welcher Anwendung gelten diese Werte? | Ticket-Service | `application.properties` von TicketManagement3. Der Name muss mit der Annotation übereinstimmen. |
| | 2 | Wer nimmt `GET localhost:8080/tickets/7` zuerst entgegen? | Gateway | Port 8080 = api-gateway |
| | 3 | Wer zeigt den Zustand des Breakers an? | Ticket-Service | `/actuator/circuitbreakers` auf dem (zufälligen) Port des Ticket-Service, Port aus Eureka |
