# Aufgabe 08 – CI-Pipeline mit GitHub Actions: Build und Test

Workflow: [`.github/workflows/build.yml`](../.github/workflows/build.yml) · PR #9 · Härtung PR #12 · Actions: <https://github.com/AdminGodZ/bbw-m324-trackzilla/actions/workflows/build.yml>

## Aufbau von `build.yml`

| Teil | Umsetzung |
| --- | --- |
| Trigger | `push` und `pull_request` auf `main`, dazu `workflow_dispatch` mit Schalter `use-cache` (für den Cache-Vergleich) |
| Rechte | `permissions: contents: read` (nur lesen) für den Workflow. Mehr bekommen nur zwei Jobs auf `main`: `snapshot-deploy` (`packages: write`, Aufgabe 09) und `dependency-graph` (`contents: write`, Aufgabe 10). |
| Parallelität | `concurrency` bricht bei Pull Requests ältere Läufe ab, wenn neue Commits kommen. Auf `main` wird kein laufender Lauf abgebrochen, sonst könnte ein neuer Merge einen SNAPSHOT-Deploy mittendrin unterbrechen (PR #30). Ein noch wartender Lauf wird durch den neueren ersetzt, der dann den neueren Stand deployt. |
| Job `build` | `actions/checkout@v7` → `actions/setup-java@v6` (Temurin) → Maven-Cache → Wrapper vorbereiten → `./mvnw -B -ntp verify` |
| Maven-Cache | Wie im Auftrag mit `setup-java` und `cache: maven` umgesetzt (PR #9), damit ist auch der Vergleich unten gemessen. **Abweichung seit PR #27:** `actions/cache@v6` mit `restore-keys`, weil `cache: maven` nach jeder POM-Änderung leer startet und Maven Central dann mit 429 antwortete (siehe Nachtrag unten). |
| Testresultate | Job-Summary mit einer Tabelle aller Testklassen ([`test-summary.py`](../.github/scripts/test-summary.py)) und `actions/upload-artifact@v7` für `**/target/surefire-reports/` (auch bei rotem Build: `if: always()`) |
| JARs | Artefakt `service-jars` mit den Fat-JARs aller Anwendungen (nur im Java-17-Lauf, 7 Tage aufbewahrt) |
| Erweiterung Matrix | `matrix.java: ['17', '21']`, `fail-fast: false`: beide Versionen werden parallel getestet |
| Erweiterung Aufgabe 09 | Job `snapshot-deploy`, siehe [Aufgabe 09](Aufgabe-09.md) |

Build-Badge im [README](../README.md):

![README mit Badge](img/a08-readme-badge.png)

## Grüner Lauf

Lauf #54 auf `main`: beide Matrix-Jobs, danach SNAPSHOT-Deploy und Meldung an den Dependency Graph, alles grün, 3 Artefakte (`service-jars` und die Testberichte für Java 17 und 21):

![Grüner Lauf #54 mit Jobs und Artefakten](img/a08-run-gruen.png)

Übersicht aller Läufe. Die roten Läufe sind der absichtliche Testbruch (#3) und zwei Netzwerkfehler (#2, #5, siehe unten):

![Workflow-Läufe](img/a08-actions-liste.png)

## Branch-Protection und roter Lauf

`main` ist geschützt (per GitHub-API gesetzt): Pflicht-Checks `build (Java 17)` und `build (Java 21)`, der Branch muss aktuell sein (`strict`), gilt auch für Admins, Force-Push und Löschen sind verboten.

![Branch-Protection](img/a08-branch-protection.png)

Test: PR #10 ändert in `PersonDtoTest` die Erwartung absichtlich auf `"Richards, Mary"`. Beide Matrix-Jobs werden rot, GitHub meldet `mergeStateStatus: BLOCKED`, und `gh pr merge` wird mit *"the base branch policy prohibits the merge"* abgelehnt. Der PR wurde danach ungemergt geschlossen.

![Rote Pipeline blockiert den Merge](img/a08-rot-blockiert.png)

![Roter Lauf](img/a08-run-rot.png)

## Laufzeit mit und ohne Cache

Zwei manuelle Läufe auf `main` mit identischem Code (#8 `use-cache=false`, #9 `use-cache=true`):

| | ohne Cache (#8) | mit Cache (#9) | Ersparnis |
| --- | ---: | ---: | ---: |
| Maven `Total time` Java 17 | 60.0 s | 48.9 s | −11 s (−19 %) |
| Maven `Total time` Java 21 | 50.3 s | 33.1 s | −17 s (−34 %) |
| ganzer Job Java 17 (inkl. JAR-Upload) | 82 s | 73 s | −9 s |
| ganzer Job Java 21 | 68 s | 44 s | −24 s |

Der Cache (`~/.m2/repository`, ca. 112 MB) wird über einen Hash aller `pom.xml` adressiert (gemessen mit `setup-java` und `cache: maven`). Ohne Cache lädt Maven jede Abhängigkeit neu aus Maven Central. Die Ersparnis ist in TrackZilla moderat, weil Maven Central von den Runnern aus schnell ist. Bei mehr Abhängigkeiten oder einem langsamen Repository wird sie grösser. Zusätzlich schont der Cache Maven Central und senkt das Risiko von Netzwerkfehlern.

## Härtung: Netzwerkfehler beim Maven Wrapper

Zwei Läufe auf `main` (#2 und #5) scheiterten **nicht am Code**, sondern beim Download von `apache-maven-3.9.9-bin.zip` durch den Wrapper. Einmal kam sofort `wget: Failed to fetch`, einmal hing `wget` rund 13 Minuten. Lösung in PR #12: Das Skript [`mvnw-warmup.sh`](../.github/scripts/mvnw-warmup.sh) startet `./mvnw -v` mit 120 s Timeout und bis zu 3 Versuchen, bevor der eigentliche Build läuft. Die Maven-Distribution cachte damals `setup-java@v6` mit (`setup-java-…-maven-wrapper-…`). Seit PR #27 liegt `~/.m2/wrapper` im eigenen Cache-Schritt (siehe Nachtrag).

> **Nachtrag (nach Aufgabe 12, PR #27):** Mehrmals scheiterte ein Lauf direkt nach einer Änderung an einer `pom.xml` mit **429 Too Many Requests** von Maven Central. `setup-java` mit `cache: maven` stellt bei einem neuen Hash gar nichts wieder her, also lädt Maven den ganzen Baum neu. Seither cacht `actions/cache@v6` `~/.m2/repository` und `~/.m2/wrapper` mit `restore-keys: maven-<os>-`: Bei einem neuen Hash dient der letzte Cache als Basis, und Maven lädt nur die geänderten Abhängigkeiten. Eigene Artefakte (`ch/clip`) sind ausgenommen. Der Schalter `use-cache` für den Vergleich oben funktioniert weiterhin.

## Warum `-B` und `verify`?

- **`-B` (batch mode):** Maven läuft nicht interaktiv. Es stellt nie eine Rückfrage, die in der Pipeline ewig hängen würde, und gibt keine Farb- und Fortschrittscodes aus, die das Log unlesbar machen. Zusammen mit `-ntp` (*no transfer progress*) bleibt das Log kurz.
- **`verify` statt `package`:** `verify` umfasst `package` und führt zusätzlich die Phasen `pre-integration-test`, `integration-test` und `post-integration-test` sowie die Phase `verify` selbst aus (z. B. Failsafe-Integrationstests, Code-Coverage-Grenzen mit JaCoCo). Es ist die vollständigste Prüfung, **ohne** etwas zu installieren (`install`) oder zu veröffentlichen (`deploy`). Genau das will man in CI: alles prüfen, nichts verändern.

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a08-branch-protection.txt`](logs/a08-branch-protection.txt), [`a08-rot.txt`](logs/a08-rot.txt)
