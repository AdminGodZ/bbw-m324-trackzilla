# Aufgabe 10 – Container-Image und Abschluss-Reflexion

Upgrade Spring Boot: PR #16 · Image, ghcr.io, Dependabot: PR #17 · Sicherheits-Patches: PR #23

## Image bauen: zwei Hürden

Der Befehl aus der Aufgabe scheiterte zuerst zweimal:

![Zwei Fehlversuche](img/a10-build-image-fehler.png)

1. **`-pl TicketManagement3` ohne `-am`:** Maven baut nur dieses Modul und sucht `trackzilla-common:1.1.0-SNAPSHOT` im lokalen Repository. Dort lag es noch nicht. Lösung: zuerst `./mvnw -pl trackzilla-common -am install`, oder den Build mit `-am` starten.
2. **Docker 29 lehnt Spring Boot 3.3.3 ab:** Das Plugin ruft die Docker-API fest in Version 1.24 auf (`/v1.24/images/create`), Docker 29 verlangt mindestens 1.40 (`400 Bad Request`). Erst ab Spring Boot 3.4.12 handelt das Plugin die API-Version aus. Der Runner in GitHub Actions hätte dasselbe Problem.

**Upgrade im Parent (PR #16):** Beim Bauen meldete der Paketo-Buildpack *«Open Source updates for 3.4.x ended on 2025-12-31»*. Darum ging das Upgrade direkt auf **Spring Boot 3.5.16** und Spring Cloud 2025.0.3. Dafür reichten zwei Zeilen im Parent. Zusätzlich hat das Gateway den Starter `spring-cloud-starter-gateway-server-webflux` bekommen, weil der alte Name deprecated ist. Auch für 3.5.x sind die Open-Source-Updates seit 2026-06-30 vorbei. Das betrachte ich unten bei den Sicherheitsrisiken.

Konfiguration im [POM von TicketManagement3](../TicketManagement3/pom.xml): Image `${image.repository}:${project.version}` mit Standardwert `ghcr.io/admingodz/trackzilla-ticketmanagement3`. Dazu kommt das Label `org.opencontainers.image.source` (über `BP_OCI_SOURCE`), damit ghcr.io das Image mit dem Repository verknüpft. Es gibt kein Dockerfile: Die Cloud Native Buildpacks erkennen Java 17 aus dem Manifest, nehmen eine Liberica-JRE und bauen ein geschichtetes Image, das als Nicht-Root-Benutzer (`1002`) läuft.

![build-image erfolgreich](img/a10-build-image.png)

## Container testen

```bash
docker run -d --name ticketmanagement3 -p 8080:8080 \
  -e SERVER_PORT=8080 \
  -e EUREKA_CLIENT_SERVICEURL_DEFAULTZONE=http://host.docker.internal:8761/eureka/ \
  ghcr.io/admingodz/trackzilla-ticketmanagement3:1.1.0-SNAPSHOT
```

- `SERVER_PORT=8080` überschreibt `server.port=0`, sonst wäre der Port im Container zufällig und `-p 8080:8080` würde ins Leere zeigen.
- `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` überschreibt `eureka.client.serviceUrl.defaultZone` (Relaxed Binding von Spring Boot). Im Container zeigt `localhost` auf den Container selbst. Eureka läuft auf dem Mac und ist von dort über `host.docker.internal` erreichbar.

![Container läuft und ist registriert](img/a10-docker-run.png)

![Eureka mit dem Container](img/a10-eureka.png)

## Push nach ghcr.io im Release

Neuer Schritt in [`release.yml`](../.github/workflows/release.yml) nach dem Maven-Deploy:

```yaml
- name: Container-Image TicketManagement3 bauen und nach ghcr.io pushen
  run: |
    IMAGE="ghcr.io/${GITHUB_REPOSITORY_OWNER,,}/trackzilla-ticketmanagement3"
    ./mvnw -B -ntp -pl TicketManagement3 spring-boot:build-image -DskipTests -Dimage.repository="$IMAGE"
    docker tag "$IMAGE:$VERSION" "$IMAGE:latest"
    echo "$GITHUB_TOKEN" | docker login ghcr.io -u "$GITHUB_ACTOR" --password-stdin
    docker push "$IMAGE:$VERSION"
    docker push "$IMAGE:latest"
```

- `${GITHUB_REPOSITORY_OWNER,,}` wandelt `AdminGodZ` in Kleinbuchstaben um. Image-Namen dürfen keine Grossbuchstaben enthalten.
- `trackzilla-common` muss nicht neu gebaut werden: Der Deploy-Schritt davor hat es schon ins lokale Repository des Runners installiert (`deploy` umfasst `install`).
- Es braucht kein zusätzliches Secret: `packages: write` gilt auch für ghcr.io.
- `latest` setze ich mit `docker tag` statt mit `-Dspring-boot.build-image.tags`, weil das Property ignoriert wird, sobald `<image>` im POM konfiguriert ist (lokal getestet).

**Ergebnis mit Release v1.1.0** ([Lauf 48798701968](https://github.com/AdminGodZ/bbw-m324-trackzilla/actions/runs/48798701968)): Der Tag `v1.1.0` auf `main` hat alle drei Artefakt-Arten veröffentlicht: `trackzilla-common` und das Parent-POM 1.1.0 in GitHub Packages, das Image mit den Tags `1.1.0` und `latest` in ghcr.io und die sechs JARs im GitHub Release. Das Image ist öffentlich und mit dem Repository verknüpft (Label `org.opencontainers.image.source`). Der Smoke-Test lädt es ohne Login und startet es: Health `UP`, Circuit Breaker `CLOSED`, Tomcat 10.1.59 aus den Sicherheits-Patches.

![Release v1.1.0 geprüft](img/a10-release.png)

Transkript: [`logs/a10-release.txt`](logs/a10-release.txt). Die Warnung zur Plattform ist erwartet: Der Runner baut ein `linux/amd64`-Image, der Mac (Apple Silicon) führt es emuliert aus. Für ein Multi-Arch-Image müsste der Release zusätzlich auf einem ARM-Runner bauen. Das ist für TrackZilla nicht nötig.

![Image in ghcr.io, verknüpft mit dem Repository](img/a10-ghcr.png)

![GitHub Release 1.1.0](img/a10-github-release.png)

## Reflexion

**1) Welche Artefakt-Typen gibt es in TrackZilla?**
Das **Library-JAR** `trackzilla-common` enthält nur unsere Klassen (6 KB) und wird über GitHub Packages verteilt. Die Abhängigkeiten stehen im POM und löst der Konsument selbst auf. Die **Fat-JARs** der fünf Anwendungen (48–89 MB) enthalten alle Abhängigkeiten unter `BOOT-INF/lib` und starten mit `java -jar`. Sie liegen als CI-Artefakt und im GitHub Release. Das **OCI-Image** bringt zusätzlich JRE und Betriebssystem-Schicht mit. Es läuft überall, wo es eine Container-Runtime gibt, und liegt in ghcr.io. Dazu kommt das **Parent-POM** `ch.clip:bugtracker` als reines POM-Artefakt, ohne das die Library nicht auflösbar ist.

**2) Breaking Change in trackzilla-common, ein Service nutzt noch die alte Version?**
Solange der Service die alte Version fest referenziert, passiert zunächst nichts: Er baut und läuft mit der alten Library weiter, denn Releases in GitHub Packages sind unveränderlich. Problematisch wird es zur Laufzeit zwischen Services: Ändert sich das JSON eines DTO (z. B. ein umbenanntes Feld), verstehen sich ein alter und ein neuer Service nicht mehr. Der Fehler zeigt sich erst beim Aufruf, nicht beim Kompilieren. Darum gilt SemVer: Ein Breaking Change braucht eine neue Major-Version, Felder werden zuerst nur ergänzt (wie `email` in 1.1.0, mit Kompatibilitäts-Konstruktor) und erst später entfernt. Im Reactor dagegen bauen alle Services immer mit `${project.version}`. Dort bricht ein Breaking Change sofort beim Kompilieren, was gewollt ist.

**3) Was gehört in den Parent, was ins Modul?**
In den Parent gehört alles, was für alle gleich sein muss: Spring-Boot-Parent und damit die Boot-Version, `java.version`, Encoding, BOM-Import von Spring Cloud, `dependencyManagement` (Versionen ohne Abhängigkeiten, auch die von `trackzilla-common` und die Sicherheits-Patches), `distributionManagement`, Enforcer-Regeln und Plugin-Konfiguration. Ins Modul gehört nur, was dieses Modul braucht: seine Abhängigkeiten ohne Versionsnummer, modulspezifische Plugins (z. B. die Image-Konfiguration in TicketManagement3) und `maven.deploy.skip` bei Anwendungen. Der Nutzen zeigte sich beim Upgrade: zwei Zeilen im Parent für sechs Module.

**4) Sicherheitsrisiken bei Tokens und Dependencies?**
*Tokens:* Ein Personal Access Token hat die Rechte des ganzen Kontos und läuft lange. Gelangt es in ein Repository, ein Log oder einen Screenshot, kann jemand Packages überschreiben oder Code pushen. Darum liegt mein PAT nur in `~/.m2/settings.xml` (Rechte 600), ist im Screenshot maskiert, hat nur den Scope `write:packages` (schliesst Lesen ein) und läuft am 09.02.2027 ab. In der CI gibt es keinen PAT: Das `GITHUB_TOKEN` gilt pro Lauf, nur für dieses Repository und nur mit den Rechten aus `permissions`. `build.yml` darf nur lesen, nur Release und Snapshot dürfen schreiben.
*Dependencies:* Jede Abhängigkeit bringt transitiv weitere mit. Eine Lücke irgendwo im Baum ist unsere Lücke. Weitere Risiken sind manipulierte Pakete (Supply Chain), ungepinnte GitHub Actions und veraltete Versionen. Gegenmittel bei uns: Versionen zentral im Parent, Dependabot-Alerts und -Updates, Actions mit fester Major-Version und minimalen `permissions`. Der wichtigste Befund folgt unten: Das grösste Risiko ist eine Framework-Version **ohne Support**.

## Erweiterung: Dependabot

- [`.github/dependabot.yml`](../.github/dependabot.yml): wöchentliche Updates für Maven (Spring-Abhängigkeiten gruppiert, kein Sprung auf Spring Boot 4 oder Spring Cloud 2026) und GitHub Actions. Dependabot-Alerts sind im Repository aktiviert.
- Problem: GitHub löst Parent und BOM-Importe aus der `pom.xml` nicht auf und sah nur **ein** Paket. Darum meldet der neue Job `dependency-graph` in `build.yml` den vollständigen, aufgelösten Maven-Baum (`advanced-security/maven-dependency-submission-action`).
- Ergebnis: **45 Schwachstellen** (11 kritisch, 15 hoch, 19 mittel, je Advisory gezählt; 167 Meldungen, weil jedes Modul einzeln zählt), dazu 6 Update-PRs:
  - #19 (Spring Cloud 2026.0) und #24 (Spring Cloud 2025.1) habe ich mit Begründung geschlossen. Beide Release-Trains gehören zu Spring Boot 4, der Build war rot (Eureka-Server startet nicht). Die Ignore-Regel gilt jetzt für `>= 2025.1.0`, Patches 2025.0.x kommen weiterhin.
  - #20, #21, #25 und #26 (Maven 3.10.3, Wrapper 3.3.4, Guava 33.8.0, Bouncy Castle 1.87) waren grün und sind gemergt.

**Nach PR #23:** Die Sicherheits-Patches im Parent stehen in [`pom.xml`](../pom.xml) (Properties für Tomcat, Jackson, Netty, Log4j, HttpClient 5, FreeMarker und Einträge in `dependencyManagement` vor dem BOM-Import). Nach dem nächsten Lauf von `dependency-graph` auf `main` hat GitHub **41 von 45 Advisories automatisch als behoben markiert** (150 von 167 Meldungen). Offen bleiben 4 Advisories in Spring Framework 6.2, für die es keine Open-Source-Version mit Fix gibt (siehe unten).

![Dependabot-Alerts nach PR #23](img/a10-dependabot.png)

Transkript: [`logs/a10-dependabot.txt`](logs/a10-dependabot.txt)

**Bewertung einer Meldung: CVE-2026-55276 in Tomcat (GHSA-mqg3-r7h5-24x4, kritisch, CVSS 9.1)**

| Frage | Bewertung |
| --- | --- |
| Betroffen? | Ja, `tomcat-embed-core` 10.1.55 (betroffen sind 10.1.0-M1 bis 10.1.55). Er steckt in UserManagement3, TicketManagement3, ApplicationCatalog3 und eureka-server. |
| Worum geht es? | Beim **Logging der effektiven `web.xml`** fehlen spezielle Rollen und leere Autorisierungs-Constraints. Ein Administrator kann dadurch die Sicherheitskonfiguration falsch einschätzen. |
| Ausnutzbar bei uns? | Praktisch nein. Spring Boot nutzt Tomcat embedded ohne `web.xml`, `logEffectiveWebXml` ist nicht aktiv, und wir haben keine Container-Security-Constraints. Der CVSS-Wert 9.1 beschreibt den schlimmsten Fall, nicht unser Setup. |
| Massnahme | Trotzdem aktualisiert: `tomcat.version=10.1.59` im Parent behebt auch die übrigen Tomcat-Meldungen. Dafür reicht eine Property, ohne Codeänderung (PR #23). |

**Nicht behebbar ohne Major-Upgrade:** Die 4 offenen Advisories betreffen Spring Framework 6.2.19 und haben **keine Open-Source-Version mit Fix** in der 6.2-Linie:

| CVE | Komponente | Thema | Bei uns |
| --- | --- | --- | --- |
| CVE-2026-47890 (kritisch) | `spring-webmvc` | SSE-Stream-Korruption beim Rendern von View-Fragmenten | keine Server-Sent Events mit Fragmenten |
| CVE-2026-47884 (kritisch) | `spring-webmvc` | Pfad-Begrenzung in `XsltView` | keine `XsltView` |
| CVE-2026-47892 (kritisch) | `spring-webflux` | Header-Prädikate in funktionalen Endpunkten umgehbar | Gateway und Ticket-Service nutzen keine `RouterFunction` mit Header-Prädikaten |
| CVE-2026-59281 (mittel) | `spring-web` | XSS über `EscapedErrors` | keine serverseitigen HTML-Views, nur JSON |

Das Risiko ist also gering. Bleibende Lösung ist aber nur Spring Boot 4 (Spring Framework 7). Das ist der nächste technische Schritt für TrackZilla und ein eigenes Migrationsprojekt (Jackson 3, Spring Cloud 2025.1, neue Starter).
