# Aufgabe 07 – Artefakt aus dem Remote-Repository konsumieren

Separates Projekt: <https://github.com/AdminGodZ/bbw-m324-trackzilla-reporting> (eigenes Repository, kein Modul im Reactor)

![Konsumenten-Repository bbw-m324-trackzilla-reporting auf GitHub, PR #1 (Update auf 1.0.1, Aufgabe 09)](img/a07-github-pr.png)

## Projekt `trackzilla-reporting`

- einfaches Maven-JAR (`ch.clip:trackzilla-reporting`), Java 17, **ohne** TrackZilla-Parent
- Abhängigkeit `ch.clip:trackzilla-common:1.0.0`, die Version steht im Property `trackzilla-common.version` (seit Aufgabe 09: `1.0.1`)
- `PersonReport` formatiert `PersonDto`-Objekte, `ReportingApp.main` gibt einen kleinen Report aus, `PersonReportTest` gibt einen `PersonDto` aus und prüft `fullName()`

```xml
<repositories>
  <repository>
    <id>github</id>   <!-- muss gleich heissen wie <server><id> in ~/.m2/settings.xml -->
    <url>https://maven.pkg.github.com/AdminGodZ/bbw-m324-trackzilla</url>
    <snapshots><enabled>false</enabled></snapshots>
  </repository>
</repositories>
```

`<distributionManagement>` (Aufgabe 06) sagt, **wohin** deployt wird. `<repositories>` sagt, **woher** Abhängigkeiten geladen werden. Die Zugangsdaten kommen in beiden Fällen über die gleiche `id` aus `settings.xml`.

## Laden aus dem Remote

Vorher wurde das lokale Artefakt gelöscht (`rm -rf ~/.m2/repository/ch/clip`), damit sicher aus GitHub Packages geladen wird:

![Download aus GitHub Packages](img/a07-remote.png)

Im Log stehen die Zeilen `Downloading from github: …`. Maven lädt erst die POM von `trackzilla-common`, dann deren **Parent-POM** `ch.clip:bugtracker:1.0.0` und zuletzt das JAR. Darum musste der Parent in Aufgabe 06 mit veröffentlicht werden. Die Ausgabe `PersonDto[id=1, firstName=Mary, lastName=Richards, role=SW-Engineer]` zeigt die Version 1.0.0 noch ohne `email`.

## Fehlerfälle

![Fehlerfälle](img/a07-fehler.png)

| Fehlerfall | Meldung | Ursache und Lösung |
| --- | --- | --- |
| Falsche `id` im `<repository>` (`gh` statt `github`) | `status code: 401, reason phrase: Unauthorized` | Maven findet keinen `<server>` mit der id `gh` und sendet die Anfrage **ohne** Zugangsdaten. GitHub Packages verlangt aber auch zum Lesen ein Token. Lösung: ids angleichen. |
| Abgelaufenes oder ungültiges Token (simuliert mit eigener `settings.xml` und `-s`) | `status code: 401, reason phrase: Unauthorized` | Zugangsdaten werden gesendet, aber abgelehnt. Gleiche Meldung wie oben, darum zuerst die id prüfen, dann das Token. Lösung: neues Token mit `read:packages` erstellen. |
| Falsche Version (`9.9.9`) | `Could not resolve dependencies … Could not find artifact ch.clip:trackzilla-common:jar:9.9.9 in github` | Anmeldung klappt, aber die Version existiert nicht. Maven fragt nacheinander alle Repositories (github, central) an. |

## Cache-Probleme und `-U`

- Maven merkt sich, dass eine Version **nicht gefunden** wurde (Datei `*.lastUpdated` in `~/.m2`), und fragt bis zum Update-Intervall (Standard: täglich) nicht erneut nach. Ein Build schlägt dann mit `… was cached in the local repository and resolution is not reattempted until the update interval of github has elapsed or updates are forced` fehl, obwohl die Version inzwischen veröffentlicht ist. Echtes Beispiel mit Version 1.0.1: [Aufgabe 09](Aufgabe-09.md#konsument-auf-101-aktualisieren--u).
- `-U` (`--update-snapshots`) erzwingt die erneute Prüfung der Remote-Repositories, auch für zwischengespeicherte Fehlschläge.
- Notlösung: den betroffenen Ordner löschen (`rm -rf ~/.m2/repository/ch/clip/trackzilla-common`).
- Ein 401 wird von Maven 3.9 nicht zwischengespeichert. Nach dem Korrigieren des Tokens klappt der nächste Build sofort.

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a07-fehler.txt`](logs/a07-fehler.txt), [`a07-remote.txt`](logs/a07-remote.txt)
