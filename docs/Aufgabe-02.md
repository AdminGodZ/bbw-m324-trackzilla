# Aufgabe 02 – Sauberes Multi-Modul-Projekt mit Parent-POM

Branch: `feature/parent-pom` · Commit: `build: einheitlicher Parent, eureka-server als Modul`

![PR #2 auf GitHub: Branch feature/parent-pom mit dem Commit d140aa9, gemergt](img/a02-github-pr.png)

## Was geändert wurde

| Unstimmigkeit (Aufgabe 01) | Lösung |
| --- | --- |
| eureka-server fehlt in `<modules>` | Steht jetzt im Parent. Der Reactor baut alle Module. |
| Module erben nicht vom Parent | eureka-server, UserManagement3, TicketManagement3, ApplicationCatalog3 haben `ch.clip:bugtracker` als Parent und erben `groupId` und `version`. |
| Parent 3.1.5, Module 3.3.3 | Parent erbt von `spring-boot-starter-parent:3.3.3`. Die Boot-Version steht nur noch dort. |
| `spring-cloud.version` 4× einzeln | Einmal im Parent (`2023.0.3`) plus BOM-Import in `<dependencyManagement>`. |
| H2-Version hart codiert (3×) | Property `h2.version=2.3.232` im Parent. Sie überschreibt die von Spring Boot verwaltete Version. |
| Hart codierte Versionen (data-jpa, data-rest, eureka-client, spring-cloud-commons) | Entfernt. Versionen kommen aus Boot- bzw. Cloud-BOM. `spring-cloud-commons` ist nicht mehr direkt deklariert, es kommt transitiv über den Eureka-Client. |
| Actuator doppelt im Parent | Parent-`<dependencies>` neu aufgebaut (siehe unten). |
| `java.version` in jedem POM | Nur im Parent. |
| groupId `ch.bbw`/`ch.clip` gemischt | Alle Module erben `ch.clip`. ApplicationCatalog3 heisst neu `ch.clip:ApplicationCatalog3`. Mit `bugtracker` hätte er mit dem Parent kollidiert. |
| 6 Maven-Wrapper (3.9.5 / 3.9.7) | Ein Wrapper im Root, auf Maven 3.9.9 aktualisiert (später per Dependabot auf 3.10.3, PR #20). Die Modul-Wrapper sind gelöscht. |
| Tote Konfiguration | H2-Properties im eureka-server und die ungenutzten Testcontainers-Abhängigkeiten in ApplicationCatalog3 entfernt. |

> **Nachtrag (Aufgabe 10):** Der Nutzen des Parents zeigte sich später: Für `spring-boot:build-image` mit Docker 29 war ein neueres Spring Boot nötig, weil das Plugin von 3.3.3 die Docker-API 1.24 anspricht. Das Upgrade auf `spring-boot-starter-parent:3.5.16` und Spring Cloud `2025.0.3` brauchte für alle sechs Module nur **zwei geänderte Zeilen im Parent**. Dazu kam ein neuer Starter-Name im Gateway (`spring-cloud-starter-gateway-server-webflux`), weil der alte in Spring Cloud 2025.0 deprecated ist (siehe [Aufgabe 10](Aufgabe-10.md)).

`api-gateway` bleibt in diesem Schritt unverändert (eigener Parent). Eingebunden habe ich es später in PR #5 (zur Zeit von [Aufgabe 05](Aufgabe-05.md)), ausgebaut in [Aufgabe 11](Aufgabe-11.md).

## Entscheid: Was gehört in die `<dependencies>` des Parents?

Alles in den Parent-`<dependencies>` bekommt **jedes** Kind-Modul, ob es will oder nicht. Deshalb gilt:

- **Nicht im Parent:** Actuator und Eureka-Client. eureka-server ist selbst die Registry: Er bringt über `spring-cloud-starter-netflix-eureka-server` alles mit, was er braucht, und ist so konfiguriert, dass er sich nicht selbst registriert. Ein zusätzlicher Client-Starter wäre dort überflüssig. Vor allem darf die Library `trackzilla-common` (Aufgabe 03) keinen Eureka-Client und keinen Actuator erben, sonst schleppt jeder Konsument einen halben Microservice mit. Auch `spring-boot-starter-web`, JPA, H2 und Data REST gehören nicht hinein: Das Gateway (WebFlux) würde mit `spring-boot-starter-web` nicht mehr starten. Die Library soll keine Laufzeit-Abhängigkeiten erzwingen.
- **Im Parent:** nur `spring-boot-starter-test` (Scope `test`). Wirklich jedes Modul hat Tests, und der Test-Scope wird nicht an Konsumenten weitergegeben.
- **Versionen** gehören in `<dependencyManagement>` bzw. Properties. So steht jede Version an genau einer Stelle, und jedes Modul wählt selbst, welche Abhängigkeiten es braucht.
- `spring-boot-maven-plugin` steht bewusst **nicht** in den Parent-`<plugins>`. Sonst würde auch die Library zu einem Fat-JAR umgepackt.

## Reactor-Build

`./mvnw -q clean verify` läuft ohne Ausgabe durch (Exit 0). Alle Module erscheinen im Reactor mit SUCCESS:

![Reactor-Build](img/a02-reactor.png)

## Teilbuild mit `-pl` und `-am`

![Teilbuild](img/a02-pl-am.png)

- `-pl TicketManagement3` (*projects*) baut nur das gewählte Modul.
- `-am` (*also make*) baut zusätzlich alle Module, von denen das gewählte abhängt. Hier ist das nur der Parent `trackzilla`. Ab Aufgabe 04 kommt `trackzilla-common` dazu.
- **Ohne `-am`** wird nur TicketManagement3 gebaut. Das klappt im Moment noch, weil der Parent über `relativePath` (Standard `../pom.xml`) direkt aus dem Dateisystem gelesen wird. Sobald das Modul von `trackzilla-common` abhängt, muss diese Library ohne `-am` bereits im lokalen Repository `~/.m2` liegen (siehe Aufgabe 04).

## Erweiterung: maven-enforcer-plugin

Im Parent konfiguriert: `requireJavaVersion [17,)` und `requireMavenVersion [3.9,)`. Die Plugin-Version kommt aus dem `pluginManagement` von Spring Boot. Die Mindestversionen sind Properties (`trackzilla.min.java`, `trackzilla.min.maven`), Regel und Fehlermeldung nutzen dieselbe Property. So lässt sich der Abbruch ohne Änderung am POM testen: Mit `-Dtrackzilla.min.java=21` bricht der Build unter Java 17 ab, mit `-Dtrackzilla.min.maven=4.0` unter Maven 3.10.3:

![Enforcer](img/a02-enforcer.png)

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a02-enforcer.txt`](logs/a02-enforcer.txt), [`a02-pl-am.txt`](logs/a02-pl-am.txt), [`a02-reactor.txt`](logs/a02-reactor.txt)
