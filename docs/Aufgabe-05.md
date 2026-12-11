# Aufgabe 05 – Versionierung: SNAPSHOT, Release und SemVer

Branches: `release/1.0.0` (PR #6), danach `feature/1.1.0-snapshot` · Tag: `v1.0.0` auf Commit `cf111b6`

## Ablauf

| Schritt | Befehl | Ergebnis |
| --- | --- | --- |
| 1. Release-Version setzen | `./mvnw versions:set -DnewVersion=1.0.0 -DgenerateBackupPoms=false` | `git diff`: alle **7 POMs** geändert (Parent und 6 Module, je 1 Zeile) |
| 2. Bauen | `./mvnw clean install` | alle Tests grün, JARs heissen `*-1.0.0.jar` |
| 3. Release mergen | PR #6 `release: 1.0.0` → `main` | |
| 4. Taggen | `git tag -a v1.0.0 -m "Release 1.0.0"` und `git push origin v1.0.0` | Tag auf dem Merge-Commit `cf111b6` |
| 5. Deploy | `./mvnw -pl trackzilla-common -am deploy` | siehe [Aufgabe 06](Aufgabe-06.md) |
| 6. Nächste Entwicklungsversion | `./mvnw versions:set -DnewVersion=1.1.0-SNAPSHOT -DgenerateBackupPoms=false` | wieder 7 POMs, Commit auf `feature/1.1.0-snapshot` |

`versions:set` ändert den Parent und alle Module in einem Durchgang, weil die Module die Version vom Parent erben und Maven die `<parent><version>` überall nachzieht. Deshalb musste das api-gateway vorher in den Parent (PR #5). Mit eigenem Parent wäre es auf `0.0.1-SNAPSHOT` stehen geblieben.

![versions:set und Tag](img/a05-release-tag.png)

![install 1.0.0](img/a05-install.png)

![1.1.0-SNAPSHOT](img/a05-snapshot.png)

Tag auf GitHub:

![Tag v1.0.0 auf GitHub](img/a05-github-tag.png)

## Neues Feld `email` in `PersonDto`: Patch, Minor oder Major?

**Entscheid: Minor (1.0.0 → 1.1.0).**

- Es kommt eine **neue Funktion** dazu, die bestehende Nutzer nicht bricht. Patch ist nur für Fehlerkorrekturen ohne neue API gedacht, das passt hier also nicht.
- **JSON:** Ein zusätzliches optionales Feld stört alte Konsumenten nicht. Spring/Jackson ignoriert unbekannte Felder (`FAIL_ON_UNKNOWN_PROPERTIES=false`), fehlt `email`, ist es `null`.
- **Java-API:** Weil `PersonDto` ein Record ist, würde eine neue Komponente den kanonischen Konstruktor ändern. `new PersonDto(id, first, last, role)` würde dann nicht mehr kompilieren, und das wäre Major. Darum behält `PersonDto` den **alten 4-Parameter-Konstruktor** (`@since 1.0.0`), der `email = null` setzt. Beleg: `UserManagement3` (`Person.toDto()`) und `ApplicationCatalog3` kompilieren ohne Änderung weiter.
- Die neuen Tests (`konstruktorAusVersion100SetztKeineEmail`, `emailWirdUebernommen`, `ungueltigeEmailIstUngueltig`) sichern das ab.

**Entferntes Feld:** Das wäre **Major** (2.0.0). Code, der `role()` aufruft oder den Konstruktor mit `role` nutzt, kompiliert nicht mehr. JSON-Konsumenten, die das Feld erwarten, bekommen nichts mehr. Das ist eine inkompatible Änderung der öffentlichen API.

## Warum darf ein Release nie überschrieben werden, ein SNAPSHOT aber schon?

Eine Release-Version wie `1.0.0` ist ein **unveränderliches Versprechen**: Wer `1.0.0` einbindet, muss heute und in einem Jahr bitgenau dasselbe Artefakt bekommen. Nur so sind Builds reproduzierbar. Caches (`~/.m2`, Proxies) laden ein Release nie neu. Würde es überschrieben, hätten verschiedene Rechner unbemerkt verschiedene Inhalte unter derselben Version, und ein Fehler wäre nicht mehr nachvollziehbar. GitHub Packages erzwingt das mit `409 Conflict` (siehe Aufgabe 06). Ein **SNAPSHOT** ist dagegen ausdrücklich ein *beweglicher Stand in Entwicklung*: Maven speichert jeden Deploy mit Zeitstempel (`1.1.0-20261211.122454-2`) und prüft regelmässig bzw. mit `-U` auf neuere Stände. Ein SNAPSHOT gehört deshalb nie in einen produktiven Release.

## Erweiterung: CI-friendly Versions (`${revision}`)

Nicht umgesetzt, weil die Pipeline in Aufgabe 09 die Version bewusst mit `versions:set` aus dem Tag setzt. Mit `${revision}` stünde die Version nur einmal im Parent (`<revision>1.1.0-SNAPSHOT</revision>`), und alle Module nutzten `<version>${revision}</version>`. Das `flatten-maven-plugin` ersetzt den Platzhalter vor `install`/`deploy` in der veröffentlichten POM, sonst könnten Konsumenten die Version nicht auflösen. In der Pipeline genügt dann `./mvnw deploy -Drevision=1.0.${GITHUB_RUN_NUMBER}`, ohne POM-Änderung und ohne Commit.

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a05-install.txt`](logs/a05-install.txt), [`a05-snapshot.txt`](logs/a05-snapshot.txt), [`a05-tag.txt`](logs/a05-tag.txt), [`a05-versions-set.txt`](logs/a05-versions-set.txt)
