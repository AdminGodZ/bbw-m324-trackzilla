# Aufgabe 11 – API-Gateway als einziger Eingang

Modul: [`api-gateway`](../api-gateway) · Konfiguration: [`application.yml`](../api-gateway/src/main/resources/application.yml) · Einbindung in den Parent: PR #5 · Routen, Filter, Tests: PR #18

![PR #18 auf GitHub: Gateway-Routen, Filter und Tests, alle Checks grün](img/a11-github-pr.png)

## Modul im Multi-Modul-Build

| Anforderung | Umsetzung |
| --- | --- |
| Spring Cloud Gateway, Eureka-Client, Actuator | `spring-cloud-starter-gateway-server-webflux` (neuer Name ab Spring Cloud 2025.0), `spring-cloud-starter-netflix-eureka-client`, `spring-boot-starter-actuator`. Keine Versionen im Modul. |
| Port 8080, Name | `server.port: 8080`, `spring.application.name: api-gateway` |
| Parent und `<modules>` | Erbt von `ch.clip:bugtracker`, steht in `<modules>` des Parents |
| Kein Deploy | `<maven.deploy.skip>true</maven.deploy.skip>`: Das Gateway ist eine Anwendung, keine Library |
| Release Train | `spring-cloud.version` 2025.0.3 im Parent passt zu Spring Boot 3.5.x ([Aufgabe 10](Aufgabe-10.md)) |

Routen (Präfix `spring.cloud.gateway.server.webflux.routes`):

| Pfad | Ziel |
| --- | --- |
| `/tickets/**`, `/api/v1/tickets/**` | `lb://ticket-management-service` |
| `/persons/**`, `/api/v1/persons/**` | `lb://user-management-service` |
| `/applications/**` | `lb://application-catalog-service` |
| `/api/tickets/**` (Erweiterung) | `lb://ticket-management-service` mit `RewritePath` |

## `-pl api-gateway -am verify`

![Gateway einzeln bauen](img/a11-pl-am.png)

Maven baut **nur zwei Module**: `api-gateway` (`-pl`) und das, wovon es abhängt (`-am`, *also make*). Das ist hier nur der Parent `trackzilla`. Das Gateway braucht keine Klasse aus `trackzilla-common`, es leitet HTTP-Anfragen weiter und kennt die Services nur über ihre Namen. Darum fehlen `trackzilla-common` und die Services im Reactor.

## Laufzeittest

Eureka, die drei Services und danach das Gateway gestartet. Alle sind registriert, die Services auf zufälligen Ports, das Gateway auf 8080:

![Eureka-Dashboard](img/a11-eureka.png)

![Aufrufe über das Gateway](img/a11-gateway.png)

**Wie findet das Gateway den Ticket-Service trotz `server.port=0`?** Beim Start wählt der Ticket-Service einen freien Port (hier 61972) und meldet sich mit Name, Host und genau diesem Port bei Eureka an. Das Gateway ist selbst Eureka-Client und holt die Registry alle 30 s. `lb://ticket-management-service` bedeutet: Spring Cloud LoadBalancer fragt bei jeder Anfrage die bekannten Instanzen dieses Namens ab, wählt eine aus (Round Robin) und ersetzt die URI durch `http://localhost:61972`. Der Port muss also nirgends konfiguriert werden. Er kann sich bei jedem Neustart ändern, und es können auch mehrere Instanzen laufen.

## In der Pipeline

Der CI-Lauf von PR #18 baut `api-gateway` im Reactor mit und führt die neuen Gateway-Tests aus. Das Artefakt `service-jars` enthält die Gateway-JAR. Den Pfad `api-gateway/target/*.jar` hatte ich schon beim Einbau in Aufgabe 08 in `build.yml` ergänzt.

![api-gateway in der Pipeline](img/a11-ci.png)

## Erweiterung: Filter `AddRequestHeader` und `RewritePath`

- `default-filters: AddRequestHeader=X-Gateway, trackzilla-api-gateway`: Jeder Service sieht, dass die Anfrage über das Gateway kam (z. B. für Logging oder um direkte Aufrufe zu erkennen).
- Route `/api/tickets/**` mit `RewritePath=/api/tickets(?<segment>/?.*), /api/v1/tickets$\{segment}`: Clients nutzen eine stabile URL ohne interne Versionsnummer. Das Gateway schreibt `/api/tickets/1` vor dem Weiterleiten zu `/api/v1/tickets/1` um.

![Filter](img/a11-filter.png)

Weil die Services den Header nicht zurückgeben, prüft der Test [`GatewayRoutesTest`](../api-gateway/src/test/java/ch/clip/api_gateway/GatewayRoutesTest.java) die Wirkung. Er startet das Gateway mit den echten Routen aus `application.yml`, ein Stub-HTTP-Server spielt die drei Services, und der `SimpleDiscoveryClient` löst die `lb://`-Namen auf den Stub auf. Geprüft wird: Alle Routen kommen mit dem richtigen Pfad an, der Stub empfängt `X-Gateway: trackzilla-api-gateway`, `/api/tickets/1` kommt als `/api/v1/tickets/1` an, und unbekannte Pfade liefern 404. Die Tests laufen in der CI mit.

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a11-ci.txt`](logs/a11-ci.txt), [`a11-filter.txt`](logs/a11-filter.txt), [`a11-gateway.txt`](logs/a11-gateway.txt), [`a11-pl-am.txt`](logs/a11-pl-am.txt)
