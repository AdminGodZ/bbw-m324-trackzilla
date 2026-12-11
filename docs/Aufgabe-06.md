# Aufgabe 06 – Artefakte in GitHub Packages veröffentlichen

Repository: <https://github.com/AdminGodZ/bbw-m324-trackzilla> (benannt nach der Konvention meiner BBW-Repositories `bbw-m<modul>-<thema>`, Abweichung vom Namen `trackzilla` aus dem Auftrag)
Konfiguration: PR #5 · Deploy von `v1.0.0`

## Konfiguration

**Parent-POM**: Ziel für `mvn deploy`.

```xml
<distributionManagement>
  <repository>
    <id>github</id>
    <url>https://maven.pkg.github.com/AdminGodZ/bbw-m324-trackzilla</url>
  </repository>
  <snapshotRepository>
    <id>github</id>
    <url>https://maven.pkg.github.com/AdminGodZ/bbw-m324-trackzilla</url>
  </snapshotRepository>
</distributionManagement>
```

**`~/.m2/settings.xml`**: Zugangsdaten nur lokal. Die `<id>github</id>` verbindet den Server-Eintrag mit dem Repository in der POM.

- Personal Access Token (classic) mit Scope `write:packages`, was `read:packages` einschliesst. Gültig bis 9. Februar 2027.
- Die Datei liegt **ausserhalb** des Repositories und hat die Rechte `600`, nur der Besitzer darf sie lesen. `git grep -nE 'gh[p]_[A-Za-z0-9]{36}|github_pa[t]_[A-Za-z0-9_]{22,}'` findet im Repository kein Token (Exit-Code 1). Die Klammern `[p]` und `[t]` sorgen dafür, dass das Muster nicht seine eigene Zeile in dieser Doku findet. Der maskierte Platzhalter im Transkript passt ebenfalls nicht.

![settings.xml](img/a06-settings.png)

## Fat-JARs nicht veröffentlichen

Services, eureka-server und api-gateway setzen in ihrer POM:

```xml
<properties>
  <maven.deploy.skip>true</maven.deploy.skip>
</properties>
```

Das `maven-deploy-plugin` überspringt diese Module. Veröffentlicht werden nur:

- `ch.clip:trackzilla-common`: die Library
- `ch.clip:bugtracker`: die Parent-POM. **Sie muss mit**, weil die POM der Library auf sie verweist. Ohne Parent im Remote-Repository kann ein Konsument die Library nicht auflösen (siehe Aufgabe 04). Darum wird mit `-am` deployt.

Der Skip steht bewusst nicht im Parent: Ein Property im Parent gilt auch für den Parent selbst, er würde dann nicht veröffentlicht.

## Deploy

```bash
./mvnw -B -pl trackzilla-common -am deploy
```

![Deploy](img/a06-deploy.png)

Auf GitHub erscheinen beide Packages mit Version `1.0.0`, verknüpft mit dem Repository:

![Packages-Liste](img/a06-packages-liste.png)

![Package trackzilla-common 1.0.0](img/a06-package-common.png)

## Zweiter Deploy derselben Release-Version: 409 Conflict

![409 Conflict](img/a06-deploy-409.png)

GitHub Packages lehnt das erneute Hochladen von `1.0.0` mit **HTTP 409 Conflict** ab. Releases sind dort unveränderlich. Für TrackZilla heisst das:

- Jede Änderung braucht eine **neue Versionsnummer** (z. B. `1.0.1`). Ein «schnell nochmals deployen» gibt es nicht.
- Ein fehlerhaftes Release kann man nur löschen (Package-Einstellungen) oder mit einer neuen Version ersetzen. Konsumenten, die die alte Version schon geladen haben, behalten sie im Cache.
- Darum deployt die Pipeline (Aufgabe 09) Releases nur bei einem **Tag**, also bewusst und genau einmal.

Zum Vergleich ein **SNAPSHOT** (`1.1.0-SNAPSHOT`), zweimal deployt: Beide Male klappt es. Maven legt jeden Stand mit Zeitstempel und Build-Nummer ab (`…-20261211.122432-1.jar`, `…-20261211.122454-2.jar`). Die Version bleibt «beweglich»:

![SNAPSHOT-Deploy](img/a06-snapshot-deploy.png)

## Erweiterung: lokales Repository mit Reposilite

Als Alternative zu GitHub Packages läuft Reposilite lokal in Docker (`dzikoysk/reposilite`, Port 8081). Der Deploy nutzt dieselbe POM, nur das Ziel wird per `-DaltDeploymentRepository=reposilite::http://localhost:8081/snapshots` umgelenkt. Die Zugangsdaten stehen in einer eigenen, temporären settings-Datei mit `<id>reposilite</id>`, das Token kommt aus einer Umgebungsvariable und taucht in keiner Datei auf. Wie bei GitHub Packages landen Parent (`bugtracker`) und Library mit Zeitstempel-Version im Repository:

![Deploy nach Reposilite](img/a06-reposilite.png)

![Reposilite mit trackzilla-common](img/a06-reposilite-ui.png)

Unterschied zu GitHub Packages: Reposilite braucht keinen GitHub-Account und funktioniert offline, muss aber selbst betrieben und gesichert werden. Für TrackZilla bleibt GitHub Packages das Ziel, weil Pipeline, Rechte und Repository dort schon zusammen sind.

---

Die Terminal-Bilder sind aus diesen Transkripten gerendert, mit den echten Befehlen und Ausgaben (Kürzungen siehe [README](../README.md#belege-in-der-doku)): [`a06-deploy-409.txt`](logs/a06-deploy-409.txt), [`a06-deploy.txt`](logs/a06-deploy.txt), [`a06-reposilite.txt`](logs/a06-reposilite.txt), [`a06-settings.txt`](logs/a06-settings.txt), [`a06-snapshot-deploy.txt`](logs/a06-snapshot-deploy.txt)
