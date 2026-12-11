# Aufgabe 09 – CD-Pipeline: Release-Artefakt automatisch veröffentlichen

Workflow: [`.github/workflows/release.yml`](../.github/workflows/release.yml) · PR #11 (Pipeline) · PR #14 (Bugfix 1.0.1) · Lauf: <https://github.com/AdminGodZ/bbw-m324-trackzilla/actions/runs/48787346954> · Release: <https://github.com/AdminGodZ/bbw-m324-trackzilla/releases/tag/v1.0.1>

## Aufbau von `release.yml`

| Schritt | Umsetzung |
| --- | --- |
| Trigger | `on: push: tags: ['v*']`. Nur ein Tag löst ein Release aus, ein normaler Push nie. |
| Rechte | `permissions: contents: write` (GitHub Release anlegen) und `packages: write` (Maven-Deploy), sonst nichts |
| Anmeldung | `actions/setup-java@v6` mit `server-id: github`, `server-username-env-var: GITHUB_ACTOR` (= `github.actor`), `server-password-env-var: GITHUB_TOKEN` (aus `secrets.GITHUB_TOKEN`). setup-java schreibt daraus eine `settings.xml` auf dem Runner. |
| Version | `VERSION=${GITHUB_REF_NAME#v}` (aus `v1.0.1` wird `1.0.1`), mit SemVer-Prüfung: `v1.0` oder `v1.0.1-rc` brechen ab |
| POMs setzen | `./mvnw -B versions:set -DnewVersion=1.0.1 -DgenerateBackupPoms=false` setzt die Version in allen 7 POMs |
| Prüfen | `./mvnw -B verify`: Kein Artefakt wird veröffentlicht, ohne dass alle Tests grün sind |
| Deploy | `./mvnw -B -pl trackzilla-common -am deploy -DskipTests`: die Library **und** das Parent-POM `ch.clip:bugtracker` (ohne Parent könnte der Konsument die Library nicht auflösen, siehe [Aufgabe 07](Aufgabe-07.md)). Die Services haben `maven.deploy.skip=true`. |
| Optional: Release | `gh release create v1.0.1 --generate-notes --verify-tag` mit den Fat-JARs aller Services und dem Library-JAR als Assets |

**`GITHUB_TOKEN` statt persönlichem Token:** GitHub erzeugt das Token für jeden Lauf neu. Es gilt nur für dieses Repository und nur mit den Rechten aus `permissions`, und es läuft am Ende des Jobs ab. Ein persönliches Token (PAT) würde dagegen alle Rechte meines Kontos über Monate weitergeben. Der Konsument braucht trotzdem ein eigenes Token mit `read:packages`, weil GitHub Packages auch beim Lesen eine Anmeldung verlangt.

## Warum 1.0.1 aus dem Wartungszweig?

Auf `main` steht bereits `1.1.0-SNAPSHOT` mit dem neuen Feld `PersonDto.email` (Minor-Änderung, [Aufgabe 05](Aufgabe-05.md)). Ein Tag `v1.0.1` auf `main` würde dieses Feature als Patch ausliefern. Das verletzt SemVer. Darum:

1. Zweig `release/1.0.x` ab `v1.0.0` angelegt, `release.yml` übernommen, Version `1.0.1-SNAPSHOT`.
2. Echten Fehler behoben (PR #14): `TicketRestController.getTicket(id)` hat die Person mit der **Ticket-ID** statt mit `ticket.personId` geladen. Ticket 1 gehört Person 2, angezeigt wurde aber Person 1. Neuer `TicketClient` und Test `TicketRestControllerTest` (2 Tests).
3. `v1.0.1` auf den Merge-Commit `747f15b` gesetzt und gepusht.
4. Fix danach per PR auf `main` übernommen (Cherry-Pick), damit 1.1.0 ihn auch enthält.

![Tag v1.0.1 setzen und pushen](img/a09-tag.png)

## Ergebnis auf GitHub

Lauf des Release-Workflows (1 min 50 s) und Package-Versionen per `gh`:

![Release-Workflow](img/a09-release-run.png)

Im Tab «Packages» ist `1.0.1` die neue «Latest version» von `ch.clip.trackzilla-common`:

![Package 1.0.1](img/a09-package-1.0.1.png)

Optionaler GitHub Release mit generierten Release Notes und den JARs als Assets:

![GitHub Release v1.0.1](img/a09-github-release.png)

## Konsument auf 1.0.1 aktualisieren (`-U`)

In [bbw-m324-trackzilla-reporting](https://github.com/AdminGodZ/bbw-m324-trackzilla-reporting) (PR #1) steht jetzt `<trackzilla-common.version>1.0.1</trackzilla-common.version>`.

Ich habe die Version absichtlich umgestellt, **bevor** `v1.0.1` existierte. Der erste Build scheitert mit *Could not find artifact*. Ab dem zweiten Versuch fragt Maven GitHub Packages gar nicht mehr an: Der Fehlschlag ist in `~/.m2/repository/ch/clip/trackzilla-common/1.0.1/*.lastUpdated` gespeichert.

![Reporting vor dem Release](img/a09-reporting-vorher.png)

Auch nach dem Release bleibt der Build ohne `-U` rot. Erst `-U` (*force update*) ignoriert den gespeicherten Fehlschlag, lädt POM, Parent-POM und JAR (`Downloading from github`), und der Report läuft mit 1.0.1:

![Reporting nach dem Release mit -U](img/a09-reporting-nachher.png)

## Ablaufdiagramm

![Ablauf Developer → GitHub → Actions → GitHub Packages → Konsument](img/a09-ablauf.png)

Quelle des Diagramms: [`img/a09-ablauf.html`](img/a09-ablauf.html)

## Erweiterung: SNAPSHOT bei Push auf main, Release nur per Tag

| | SNAPSHOT | Release |
| --- | --- | --- |
| Workflow / Job | `build.yml`, Job `snapshot-deploy` | `release.yml`, Job `release` |
| Auslöser | `push` auf `main`, `needs: build` (nur nach grünem Build in Java 17 und 21) | `push` eines Tags `v*` |
| Bedingung | `if: github.event_name == 'push' && github.ref == 'refs/heads/main'`, also nicht bei PRs oder `workflow_dispatch` | Tag muss SemVer `vX.Y.Z` sein |
| Version | wie im POM, muss auf `-SNAPSHOT` enden, sonst bricht der Job ab | aus dem Tag (`versions:set`) |
| In GitHub Packages | `1.1.0-SNAPSHOT`, jeder Push wird ein neuer Zeitstempel-Build | `1.0.1`, unveränderlich (erneuter Deploy: 409) |

So kann eine Release-Version nur über einen Tag entstehen. Eine SNAPSHOT-Version kann umgekehrt nie als Release erscheinen. Würde jemand auf `main` versehentlich `1.1.0` ohne `-SNAPSHOT` einchecken, stoppt der Job mit *«Auf main muss eine -SNAPSHOT-Version stehen, Releases nur per Tag»*. Zusätzlich verhindert `concurrency: group: release`, dass zwei Releases gleichzeitig laufen. Ein laufender Release wird nie abgebrochen. Werden aber mehrere Tags kurz nacheinander gepusht, ersetzt GitHub einen noch wartenden Lauf durch den neueren. Tags darum einzeln pushen und den Lauf abwarten.

**Härtung:** Nach dem Merge hing der Snapshot-Job einmal über 9 Minuten in `help:evaluate`. Im Lauf davor brauchte derselbe Schritt 3 Sekunden. Ursache war ein Download von Maven Central ohne Timeout. Seither stehen in [`.mvn/maven.config`](../.mvn/maven.config) HTTP-Timeouts (Verbindung 20 s, Anfrage 60 s) und 5 Wiederholungen für den Maven Resolver. Die Snapshot-Schritte haben zusätzlich `timeout-minutes`. Der neu gestartete Job lief in 30 s durch.

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a09-release-run.txt`](logs/a09-release-run.txt), [`a09-reporting-nachher.txt`](logs/a09-reporting-nachher.txt), [`a09-reporting-vorher.txt`](logs/a09-reporting-vorher.txt), [`a09-tag.txt`](logs/a09-tag.txt)
