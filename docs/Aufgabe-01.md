# Aufgabe 01 – Ist-Analyse: Module und Artefakte

Ausgangslage: Vorlage `bbwlc/m324-bugtracker-Vorlage` (Commit `a04b055`), unverändert importiert.
Umgebung: OpenJDK 17.0.21, Maven Wrapper 3.9.5 (Root) bzw. 3.9.7 (Module), macOS arm64.
Rohdaten: [`logs/a01-versionen.txt`](logs/a01-versionen.txt), [`logs/a01-build-*.txt`](logs/), [`tree-*.txt`](.).

![PR #1 auf GitHub: Ist-Analyse als eigener Branch, gemergt](img/a01-github-pr.png)

## Module der Vorlage

| Modul | groupId:artifactId | packaging | parent | Spring Boot | Port | spring.application.name |
| --- | --- | --- | --- | --- | --- | --- |
| *(Root)* | `ch.clip:bugtracker` | pom | spring-boot-starter-parent | **3.1.5** | – | – |
| UserManagement3 | `ch.bbw:UserManagement3` | jar | spring-boot-starter-parent | 3.3.3 | 0 (zufällig) | `user-management-service` |
| TicketManagement3 | `ch.bbw:TicketManagement3` | jar | spring-boot-starter-parent | 3.3.3 | 0 (zufällig) | `ticket-management-service` |
| ApplicationCatalog3 | `ch.bbw:bugtracker` | jar | spring-boot-starter-parent | 3.3.3 | 0 (zufällig) | `application-catalog-service` |
| eureka-server | `ch.clip:eureka-server` | jar | spring-boot-starter-parent | 3.3.3 | 8761 | – (nicht gesetzt) |
| api-gateway | `ch.clip:api-gateway` | jar | spring-boot-starter-parent | 3.3.3 | 8080 | `api-gateway` |

Rolle: drei Microservices (Spring Data REST + H2), ein Service-Registry (Eureka) und ein API-Gateway (Spring Cloud Gateway). Der Root ist nur ein **Aggregator**: Kein Modul erbt von ihm.

## Build pro Modul (`./mvnw clean package`)

| Modul | JAR in `target/` | Grösse | Libs in `BOOT-INF/lib/` |
| --- | --- | --- | --- |
| UserManagement3 | `UserManagement3-0.0.1-SNAPSHOT.jar` | 75 MB | 129 |
| TicketManagement3 | `TicketManagement3-0.0.1-SNAPSHOT.jar` | 83 MB | 159 |
| ApplicationCatalog3 | `bugtracker-0.0.1-SNAPSHOT.jar` | 74 MB | 122 |
| eureka-server | `eureka-server-0.0.1-SNAPSHOT.jar` | 54 MB | 116 |
| api-gateway | `api-gateway-0.0.1-SNAPSHOT.jar` | 50 MB | 111 |

Alle Builds sind grün. Jedes JAR ist ein Spring-Boot-**Fat-JAR** (alle Abhängigkeiten in `BOOT-INF/lib/`).

![Versionen und JARs](img/a01-build-jars.png)

![Reactor-Build der Vorlage](img/a01-reactor-vorlage.png)

## Unstimmigkeiten im Build

1. **eureka-server fehlt in `<modules>`** des Root. Der Reactor baut nur 4 von 5 Modulen.
2. **Kein Modul erbt von `ch.clip:bugtracker`.** Alle Module haben direkt `spring-boot-starter-parent` als Parent. Der Root vererbt damit nichts.
3. **Zwei Spring-Boot-Versionen:** Root `3.1.5`, alle Module `3.3.3`.
4. **Actuator doppelt** im Root-`<dependencies>` (Maven warnt: *"must be unique … duplicate declaration"*).
5. **Hart codierte Versionen:** `h2:2.3.232` (3×), `spring-boot-starter-data-jpa/-data-rest:3.3.3` in ApplicationCatalog3, `eureka-client: 4.1.3` (mit Leerzeichen!) und `spring-cloud-commons:4.1.4` in UserManagement3.
6. **`spring-cloud.version` 4× einzeln** definiert (TicketManagement3, ApplicationCatalog3, eureka-server, api-gateway). UserManagement3 hat gar keine Spring-Cloud-BOM.
7. **`java.version=17` in jedem POM** wiederholt.
8. **Uneinheitliche groupId:** `ch.clip` (Root, eureka-server, api-gateway) und `ch.bbw` (3 Services). ApplicationCatalog3 heisst `ch.bbw:bugtracker`, also gleiche artifactId wie der Root, und das JAR heisst `bugtracker-…jar` statt `ApplicationCatalog3-…jar`.
9. **Root-`<dependencies>` voller Service-Abhängigkeiten** (web, data-jpa, data-rest, hateoas, h2, devtools, restdocs) und ein ungenutztes asciidoctor-Plugin. Würden die Module vom Root erben, bekämen auch eureka-server und das reaktive api-gateway `spring-boot-starter-web`. Das Gateway würde dann nicht mehr starten (Servlet- statt WebFlux-Stack).
10. **Sechs Maven-Wrapper:** Root `3.9.5` (Wrapper 3.2.0), jedes Modul eigener Wrapper mit `3.9.7`.
11. **Tote Konfiguration:** eureka-server hat H2-Datasource-Properties ohne H2/JPA-Abhängigkeit; ApplicationCatalog3 hat Testcontainers-Abhängigkeiten, nutzt sie aber nicht.
12. Tippfehler im Root-Namen: `bugwracker`.

## Gemeinsame Abhängigkeiten der drei Microservices

Aus den Dependency-Trees ([`tree-UserManagement3.txt`](tree-UserManagement3.txt), [`tree-TicketManagement3.txt`](tree-TicketManagement3.txt), [`tree-ApplicationCatalog3.txt`](tree-ApplicationCatalog3.txt)) sind **6 direkte Abhängigkeiten in allen drei Services identisch**:

`spring-boot-starter-actuator`, `spring-boot-starter-data-jpa`, `spring-boot-starter-data-rest`, `spring-cloud-starter-netflix-eureka-client`, `h2` (runtime), `spring-boot-starter-test` (test).

Das sind Kandidaten für eine zentrale Versionsverwaltung im Parent. Sie gehören aber nicht pauschal in die Parent-`<dependencies>`, weil eureka-server und api-gateway sie nicht brauchen (siehe Aufgabe 02).

## Erweiterung: effektive POM

`./mvnw help:effective-pom` für TicketManagement3 ([`logs/a01-effective-pom-TicketManagement3.xml`](logs/a01-effective-pom-TicketManagement3.xml)) zeigt, was vom Parent `spring-boot-starter-parent:3.3.3` geerbt wird:

- **Properties:** `java.version`, `maven.compiler.release`, `project.build.sourceEncoding=UTF-8`, alle Versions-Properties (z. B. `h2.version=2.2.224` – die Module überschreiben das mit hart codiertem `2.3.232`).
- **dependencyManagement:** rund 1'850 verwaltete Abhängigkeiten aus der Spring-Boot-BOM und der importierten Spring-Cloud-BOM. Darum braucht man bei `spring-boot-starter-*` keine `<version>`.
- **pluginManagement:** Versionen und Konfiguration von 30 Plugins (compiler mit `-parameters`, surefire, jar, `spring-boot-maven-plugin` mit `repackage`).
- **Resource-Filtering** für `application*.properties/yml` mit `@…@`-Platzhaltern.

Die `<dependencies>` selbst werden nicht von `spring-boot-starter-parent` geerbt, nur deren Versionen.

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a01-build-ApplicationCatalog3.txt`](logs/a01-build-ApplicationCatalog3.txt), [`a01-build-TicketManagement3.txt`](logs/a01-build-TicketManagement3.txt), [`a01-build-UserManagement3.txt`](logs/a01-build-UserManagement3.txt), [`a01-build-api-gateway.txt`](logs/a01-build-api-gateway.txt), [`a01-build-eureka-server.txt`](logs/a01-build-eureka-server.txt), [`a01-build-root.txt`](logs/a01-build-root.txt), [`a01-shot-root.txt`](logs/a01-shot-root.txt), [`a01-shot.txt`](logs/a01-shot.txt), [`a01-versionen.txt`](logs/a01-versionen.txt)
