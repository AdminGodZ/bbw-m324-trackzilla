# Aufgabe 12 – Circuit Breaker im Ticket-Service

Code: [`TicketRestController`](../TicketManagement3/src/main/java/ch/bbw/ticketmanagement/TicketRestController.java) · Konfiguration: [`application.properties`](../TicketManagement3/src/main/resources/application.properties) · PR #22

![PR #22 auf GitHub: Circuit Breaker, Time Limiter und Gateway-Fallback, alle Checks grün](img/a12-github-pr.png)

## Umsetzung

| Anforderung | Umsetzung |
| --- | --- |
| Abhängigkeiten | `spring-cloud-starter-circuitbreaker-reactor-resilience4j` und `resilience4j-micrometer` in TicketManagement3, **ohne Version** (Spring-Cloud-BOM aus dem Parent) |
| Annotation | `@CircuitBreaker(name = "ticket-service-cb", fallbackMethod = "getFallbackTicket")` an `getTicket(Integer id)` |
| Fallback | `getFallbackTicket(Integer id, Throwable ex)`: dieselben Parameter plus `Throwable`, liefert `Mono<Ticket>` mit Titel «Fallback Ticket». Ausnahme seit PR #31: Eine unbekannte ID (`TicketNotFoundException`) gibt er als `404` weiter, und `ignoreExceptions` zählt sie nicht als Fehler. Sonst würden fünf Anfragen mit falscher ID den Breaker für alle öffnen. |
| Konfiguration | `slidingWindowSize=10`, `minimumNumberOfCalls=5`, `failureRateThreshold=50`, `waitDurationInOpenState=10s`, `permittedNumberOfCallsInHalfOpenState=3`, `resilience4j.timelimiter…timeoutDuration=2s` |
| Actuator | `management.endpoints.web.exposure.include=health,info,circuitbreakers,circuitbreakerevents`: nur die nötigen Endpunkte, nicht `env` oder `heapdump` (bis PR #30 stand hier `*`). Health-Indikator aktiv. Seit PR #31 zeigt `health` nur den Status ohne Details, den Zustand des Breakers zeigt `/actuator/circuitbreakers`. Zustandswechsel loggt ein eigener Listener auf INFO, statt Resilience4j ganz auf DEBUG zu stellen. |

Gefundene Fehler in der Vorlage (behoben in PR #22):

- **Time Limiter ohne Wirkung:** `@CircuitBreaker` allein wendet `timeoutDuration=2s` nicht an. `/tickets-slow/1` brauchte gemessen 5,03 s, und es gab keine einzige Time-Limiter-Meldung. Erst `@TimeLimiter(name = "ticket-service-cb")` bricht nach 2 s ab (Test unten).
- `getTicketSlow` verwies auf die nicht existierende Fallback-Methode `getFallbackTicketsMono`.
- `/api/v1/tickets` las die HAL-Antwort von Spring Data REST als einzelnes `Ticket` und lieferte ein Objekt mit lauter `null`.

Nachgeprüft mit Eureka, UserManagement3, TicketManagement3 und Gateway (PR #31):

- Über das Gateway liefert `GET /api/v1/tickets/1/dto` das gemeinsame `TicketDto`, eine unbekannte ID eine `ErrorResponse` mit 404.
- Sechs Aufrufe von `/api/v1/tickets/99` antworten mit 404 und lassen den Breaker auf `CLOSED` mit 0 Fehlern.
- `health` und `circuitbreakers` antworten, `env`, `heapdump` und `configprops` nicht (404).
- Ein echter Ausfall (fünf Timeouts über `/tickets-slow`) öffnet den Breaker, und das Log zeigt den Wechsel auf INFO:

![Actuator-Freigabe und TicketDto](img/a12-actuator-freigabe.png)

## Ausfall von UserManagement3

`getTicket` lädt das Ticket und danach die Person über `user-management-service`. `UserManagement3` wurde sauber gestoppt (meldet sich bei Eureka ab). Danach habe ich `GET /api/v1/tickets/1` über das Gateway aufgerufen und nach jedem Aufruf `/actuator/circuitbreakers` des Ticket-Service gelesen (Port 62942 aus Eureka). Vor dem Test stand ein erfolgreicher Aufruf im Fenster.

| Aufruf | Zustand danach | Antwort | Was passiert |
| ---: | --- | --- | --- |
| 1 | CLOSED (2 Aufrufe, 1 Fehler) | Fallback | `Connection refused`, Fehler wird gezählt |
| 2 | CLOSED (3/2) | Fallback | unter `minimumNumberOfCalls=5`: noch keine Bewertung |
| 3 | CLOSED (4/3) | Fallback | dito |
| 4 | **OPEN** (5/4 = 80 %) | Fallback | 5 Aufrufe erreicht, 80 % ≥ 50 % → Breaker öffnet |
| 5 | OPEN, `notPermitted=1` | Fallback (7 ms statt 17 ms) | User-Service wird **gar nicht mehr aufgerufen** |
| 6–8 | OPEN, `notPermitted=2…4` | Fallback | dito |

![Ausfall und Erholung](img/a12-ausfall.png)

**Erholung:** 10 s nach dem Öffnen habe ich `UserManagement3` gestartet (neuer Port 63098). Danach folgte alle 4 s ein Aufruf:

| Zeit | Zustand | Antwort | Erklärung |
| --- | --- | --- | --- |
| 14:36:50 | OPEN → HALF_OPEN | Fallback | Wartezeit vorbei, der erste Aufruf darf als Test durch |
| 14:36:50–14:36:58 | HALF_OPEN → **OPEN** | Fallback | Die 3 Testaufrufe scheitern: Der Ticket-Service kennt noch den **alten Port** 62290 (Eureka-Client- und LoadBalancer-Cache, bis etwa 30–35 s) |
| 14:37:10–14:37:18 | HALF_OPEN → OPEN | Fallback | zweiter Versuch, Cache noch nicht aktualisiert |
| 14:37:30 | OPEN → HALF_OPEN | **Original** | neuer Port bekannt, Testaufruf 1 von 3 erfolgreich |
| 14:37:39 | HALF_OPEN → **CLOSED** | Original | 3 von 3 Testaufrufen erfolgreich, Breaker wieder geschlossen |

Der Breaker war also **rund 53 s nach dem Neustart** wieder CLOSED. Die Wartezeit war 10 s, den Rest erklärt die Service Discovery: Ein neu gestarteter Service ist erst erreichbar, wenn die Clients die Registry neu geladen haben. Ein erster Versuch mit dem Code vor PR #22 zeigte genau das gleiche Muster.

Zustandswechsel und Grund jedes Fallbacks im Log des Ticket-Service:

![Log des Ticket-Service](img/a12-log.png)

`/actuator/circuitbreakers` nach der Erholung:

![Actuator](img/a12-actuator.png)

## Tests (laufen in der CI mit `verify`)

- [`TicketFallbackTest`](../TicketManagement3/src/test/java/ch/bbw/ticketmanagement/TicketFallbackTest.java): reiner Unit-Test. Er ruft `getFallbackTicket(1, exception)` **direkt** auf und prüft ID, Titel und Beschreibung des Ersatz-Tickets.
- [`TicketCircuitBreakerTest`](../TicketManagement3/src/test/java/ch/bbw/ticketmanagement/TicketCircuitBreakerTest.java): Spring-Kontext mit gemocktem `TicketClient`/`UserClient`, prüft über den AOP-Proxy
  - dass die Werte aus `application.properties` aktiv sind (10 / 5 / 50 % / 10 s / 3 / 2 s),
  - CLOSED bei 4 Fehlern, OPEN beim 5., danach `notPermittedCalls=1` und genau 5 Aufrufe beim User-Service,
  - dass der Time Limiter nach etwa 2 s abbricht und den Fallback liefert,
  - den Fall «falscher Instanzname» (siehe unten).

![Tests](img/a12-tests.png)

## Was passiert, wenn der Name nicht übereinstimmt?

Es gibt **keinen Fehler** beim Start. Resilience4j legt für einen unbekannten Namen still eine **neue Instanz mit den Standardwerten** an: Fenster 100, mindestens 100 Aufrufe, 60 s Wartezeit, Time Limiter 1 s. Der Test `falscherInstanznameBekommtStillDieStandardKonfiguration` belegt das mit `ticket-servcie-cb`. Folgen:

- Der Fallback greift weiterhin bei jeder Exception. Darum fällt der Fehler im normalen Betrieb kaum auf.
- Der Breaker öffnet aber erst nach 100 Aufrufen statt nach 5. Er schützt den Service also kaum, und die konfigurierten Werte sind wirkungslos.
- Die konfigurierte Instanz erhält keine Aufrufe mehr, sie bleibt bei 0 stehen. Den Breaker mit dem falschen Namen legt die Registry zusätzlich an (im Test sichtbar, live nicht vorgeführt).

Gegenmittel: Ein Test liest die Konfiguration über den Namen aus der Registry und prüft die erwarteten Werte. In TrackZilla übernimmt das `konfigurationAusApplicationPropertiesIstAktiv`, ein Tippfehler in der Konfiguration macht ihn rot. Zusätzlich kann der Name im Code als Konstante (`static final String`) stehen, damit alle Annotationen denselben Wert nutzen.

## Erweiterung: Circuit Breaker als Gateway-Filter

Auf der Route `/api/v1/tickets/**` im [Gateway](../api-gateway/src/main/resources/application.yml):

```yaml
filters:
  - name: CircuitBreaker
    args:
      name: gateway-ticket-cb
      fallbackUri: forward:/fallback/tickets
```

**Benötigte Abhängigkeit:** `spring-cloud-starter-circuitbreaker-reactor-resilience4j`. Die reaktive Variante ist nötig, weil das Gateway auf WebFlux läuft. Ohne sie kennt das Gateway den Filter `CircuitBreaker` nicht und startet nicht. `/fallback/tickets` beantwortet ein eigener [`FallbackController`](../api-gateway/src/main/java/ch/clip/api_gateway/FallbackController.java) im Gateway mit 503 und einer JSON-Meldung.

Wirkung bei gestopptem Ticket-Service: Die Route mit Filter liefert die verständliche Fallback-Antwort, die Route `/tickets/**` ohne Filter nur den rohen 503-Fehler. Beide Fälle prüft [`GatewayCircuitBreakerTest`](../api-gateway/src/test/java/ch/clip/api_gateway/GatewayCircuitBreakerTest.java).

![Gateway-Fallback](img/a12-gateway-fallback.png)

Die beiden Breaker ergänzen sich: `ticket-service-cb` schützt den Ticket-Service vor einem ausgefallenen User-Service und liefert ein Ersatz-Ticket. `gateway-ticket-cb` schützt die Clients, wenn der Ticket-Service selbst fehlt. Der Time Limiter im Gateway (3 s) liegt bewusst über dem des Ticket-Service (2 s), sonst würde das Gateway abbrechen, bevor der Service seinen eigenen Fallback liefern kann.

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a12-actuator-freigabe.txt`](logs/a12-actuator-freigabe.txt), [`a12-actuator.txt`](logs/a12-actuator.txt), [`a12-ausfall.txt`](logs/a12-ausfall.txt), [`a12-gateway-fallback.txt`](logs/a12-gateway-fallback.txt), [`a12-log.txt`](logs/a12-log.txt), [`a12-tests.txt`](logs/a12-tests.txt)
