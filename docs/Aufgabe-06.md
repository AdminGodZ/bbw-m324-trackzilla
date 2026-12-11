# Aufgabe 06 – Artefakte in GitHub Packages veröffentlichen

Repository: <https://github.com/AdminGodZ/bbw-m324-trackzilla> (benannt nach unserer Konvention `bbw-m<modul>-<thema>`)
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
- Die Datei liegt **ausserhalb** des Repositories und hat die Rechte `600`, nur der Besitzer darf sie lesen. `git grep ghp_` findet im Repo kein Token.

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

GitHub Packages lehnt das erneute Hochladen von `1.0.0` mit **HTTP 409 Conflict** ab. Releases sind dort unveränderlich. Für uns heisst das:

- Jede Änderung braucht eine **neue Versionsnummer** (z. B. `1.0.1`). Ein «schnell nochmals deployen» gibt es nicht.
- Ein fehlerhaftes Release kann man nur löschen (Package-Einstellungen) oder mit einer neuen Version ersetzen. Konsumenten, die die alte Version schon geladen haben, behalten sie im Cache.
- Darum deployt die Pipeline (Aufgabe 09) Releases nur bei einem **Tag**, also bewusst und genau einmal.

Zum Vergleich ein **SNAPSHOT** (`1.1.0-SNAPSHOT`), zweimal deployt: Beide Male klappt es. Maven legt jeden Stand mit Zeitstempel und Build-Nummer ab (`…-20261211.122432-1.jar`, `…-20261211.122454-2.jar`). Die Version bleibt «beweglich»:

![SNAPSHOT-Deploy](img/a06-snapshot-deploy.png)
