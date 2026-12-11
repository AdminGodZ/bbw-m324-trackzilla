# TrackZilla – Maven-Artefakte und CI/CD

[![build](https://github.com/AdminGodZ/bbw-m324-trackzilla/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/AdminGodZ/bbw-m324-trackzilla/actions/workflows/build.yml)
[![release](https://github.com/AdminGodZ/bbw-m324-trackzilla/actions/workflows/release.yml/badge.svg)](https://github.com/AdminGodZ/bbw-m324-trackzilla/actions/workflows/release.yml)

Bugtracker **TrackZilla** (aus Modul 321) als sauberes Multi-Modul-Maven-Projekt. Modul 324 (DevOps), Lernaufgabe 14.3.
Ausgangslage: Vorlage [`bbwlc/m324-bugtracker-Vorlage`](https://github.com/bbwlc/m324-bugtracker-Vorlage), deren Historie übernommen ist.

## Module

| Modul | Art | Port | Veröffentlicht |
| --- | --- | --- | --- |
| `trackzilla` (Root, `ch.clip:bugtracker`) | Parent-POM | – | GitHub Packages |
| `trackzilla-common` | Library-JAR (DTOs: `PersonDto`, `TicketDto`, `ErrorResponse`) | – | GitHub Packages |
| `eureka-server` | Service-Registry | 8761 | nein (`maven.deploy.skip`) |
| `UserManagement3` | Microservice `user-management-service` | zufällig | nein |
| `TicketManagement3` | Microservice `ticket-management-service` (Circuit Breaker) | zufällig | nein, Image auf ghcr.io |
| `ApplicationCatalog3` | Microservice `application-catalog-service` | zufällig | nein |
| `api-gateway` | Spring Cloud Gateway, einziger Eingang | 8080 | nein |

## Bauen und starten

Voraussetzung: Java 17 oder neuer (getestet mit 17 und 21). Maven kommt über den Wrapper (3.10.3). Stack: Spring Boot 3.5.16, Spring Cloud 2025.0.3.

```bash
./mvnw clean verify                       # alle Module bauen und testen
./mvnw -pl trackzilla-common -am install  # nur die Library (mit Parent) ins lokale Repository

java -jar eureka-server/target/eureka-server-*.jar           # http://localhost:8761
java -jar UserManagement3/target/UserManagement3-*.jar
java -jar TicketManagement3/target/TicketManagement3-*.jar
java -jar ApplicationCatalog3/target/ApplicationCatalog3-*.jar
java -jar api-gateway/target/api-gateway-*.jar                # http://localhost:8080/tickets

# Container-Image des Ticket-Service: öffentlich auf ghcr.io (Release-Version oder latest) ...
docker run -p 8080:8080 -e SERVER_PORT=8080 \
  -e EUREKA_CLIENT_SERVICEURL_DEFAULTZONE=http://host.docker.internal:8761/eureka/ \
  ghcr.io/admingodz/trackzilla-ticketmanagement3:1.1.0
# ... oder lokal mit Buildpacks bauen (Docker nötig), Tag = Projektversion
./mvnw -pl trackzilla-common -am install && ./mvnw -pl TicketManagement3 spring-boot:build-image
```

## CI/CD

- **[`build.yml`](.github/workflows/build.yml):** Bei Push und Pull Request auf `main` laufen `./mvnw -B verify` mit Java 17 und 21, die Testresultate und die JARs der Services werden als Artefakte gespeichert. Der Maven-Cache fällt bei geänderten POMs auf den letzten Stand zurück (`restore-keys`). `main` ist geschützt, ein Merge braucht grüne Checks. Nach jedem Push auf `main` folgen der SNAPSHOT-Deploy von `trackzilla-common` und die Meldung des Abhängigkeitsbaums an den Dependency Graph.
- **[Dependabot](.github/dependabot.yml):** wöchentliche Update-PRs für Maven und GitHub Actions sowie Sicherheitsmeldungen.
- **[`release.yml`](.github/workflows/release.yml):** Bei einem Tag `v*` wird die Version aus dem Tag gesetzt, `trackzilla-common` nach GitHub Packages deployt, das Image von TicketManagement3 (Versions-Tag und `latest`) nach ghcr.io gepusht und ein GitHub Release mit den Fat-JARs erstellt.

## Dokumentation

| Aufgabe | Thema |
| --- | --- |
| [01](docs/Aufgabe-01.md) | Ist-Analyse |
| [02](docs/Aufgabe-02.md) | Parent-POM |
| [03](docs/Aufgabe-03.md) | trackzilla-common |
| [04](docs/Aufgabe-04.md) | Einbinden in die Services |
| [05](docs/Aufgabe-05.md) | Versionierung (SNAPSHOT, Release, SemVer) |
| [06](docs/Aufgabe-06.md) | Deploy nach GitHub Packages |
| [07](docs/Aufgabe-07.md) | Konsumieren ([trackzilla-reporting](https://github.com/AdminGodZ/bbw-m324-trackzilla-reporting)) |
| [08](docs/Aufgabe-08.md) | CI: `build.yml` |
| [09](docs/Aufgabe-09.md) | CD: `release.yml` |
| [10](docs/Aufgabe-10.md) | Container-Image und Reflexion |
| [11](docs/Aufgabe-11.md) | API-Gateway |
| [12](docs/Aufgabe-12.md) | Circuit Breaker |
| [Arbeitsblätter](docs/Arbeitsblaetter.md) | Schemata und Orte zuordnen |
