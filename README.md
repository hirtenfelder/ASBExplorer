# JServiceBus Explorer

MVP eines Azure-Service-Bus-Explorers in Java 25 / JavaFX, inspiriert vom
[Service Bus Explorer](https://github.com/paolosalvatori/servicebusexplorer).

![JServiceBus Explorer](src/main/resources/com/github/hirtenfelder/jsbe/icons/app-128.png)
## Oberfläche

Nach dem Start öffnet sich das Hauptfenster zusammen mit dem Verbindungsdialog. Links erscheint nach dem
Verbinden der Baum mit Queues, Topics und Subscriptions (inkl. Filterfeld), rechts die Details der
ausgewählten Entity mit Eigenschaften, Nachrichten und Dead-Letter-Queue.

Im Verbindungsdialog wird der **Connection String** eingetragen, entweder auf Namespace-Ebene oder auf eine
einzelne Queue bzw. ein Topic beschränkt (`EntityPath=…`). Für beschränkte Connection Strings ohne
Manage-Recht lassen sich zusätzlich der **Entity-Typ** und bekannte **Subscriptions** angeben. Mit
**Verbindung merken** wird die Verbindung für den nächsten Start gespeichert.

![Hauptfenster mit Verbindungsdialog](jsbe.png)

## Starten

```bash
./gradlew run
```

In IntelliJ: `build.gradle.kts` als Gradle-Projekt laden und die Gradle-Task `application > run` ausführen.

## Ausführbare JARs (Fat-JARs) bauen

Ein Fat-JAR enthält alle Abhängigkeiten (Azure SDK, JavaFX) und startet per `java -jar`. Weil JavaFX
native Bibliotheken je Betriebssystem und Prozessor mitbringt, gibt es pro Plattform ein eigenes JAR.
Alle Varianten lassen sich auf jedem System bauen, z.B. die Mac-JARs auch unter Linux.

**Voraussetzung zum Bauen:** JDK 25. Gradle selbst wird über den Wrapper (`./gradlew`) automatisch geladen.

### Alle Plattformen

```bash
./gradlew fatJars
```

### Einzelne Plattformen

| Plattform | Gradle-Task | Ergebnis in `build/libs/` |
|---|---|---|
| macOS, Apple Silicon (M1/M2/M3/M4) | `./gradlew fatJarMacAarch64` | `JServiceBusExplorer-<version>-mac-aarch64.jar` |
| macOS, Intel | `./gradlew fatJarMacX64` | `JServiceBusExplorer-<version>-mac-x64.jar` |
| Linux, x86-64 | `./gradlew fatJarLinux` | `JServiceBusExplorer-<version>-linux-x64.jar` |
| Windows, x86-64 | `./gradlew fatJarWin` | `JServiceBusExplorer-<version>-win-x64.jar` |

Mehrere Tasks lassen sich kombinieren, z.B. `./gradlew fatJarMacAarch64 fatJarMacX64 fatJarLinux`.
In IntelliJ finden sich die Tasks im Gradle-Fenster unter **Tasks → distribution**.

> Ein normales `./gradlew build` erzeugt nur das schlanke `JServiceBusExplorer-<version>.jar` ohne
> Abhängigkeiten und ohne Startklasse – das ist **nicht** direkt ausführbar.

### Starten

Zum Ausführen genügt eine Java-25-Laufzeit (JRE oder JDK), z.B. [Eclipse Temurin](https://adoptium.net/).

**macOS** – zuerst die Architektur prüfen: `uname -m` liefert `arm64` (Apple Silicon → `mac-aarch64`)
oder `x86_64` (Intel → `mac-x64`).

```bash
java -jar JServiceBusExplorer-0.1.0-mac-aarch64.jar
```

Blockiert macOS ein heruntergeladenes JAR, hilft:
`xattr -d com.apple.quarantine JServiceBusExplorer-0.1.0-mac-aarch64.jar`

**Linux** – benötigt eine grafische Oberfläche sowie GTK 3 und Pango (auf Desktop-Distributionen
üblicherweise vorhanden, sonst z.B. `sudo apt install libgtk-3-0 libpango-1.0-0`):

```bash
java -jar JServiceBusExplorer-0.1.0-linux-x64.jar
```

Die Warnung `Unsupported JavaFX configuration: classes were loaded from 'unnamed module'` ist bei
Fat-JARs normal und kann ignoriert werden.

### Version

Die Versionsnummer steht in `build.gradle.kts` (`version = "…"`) und erscheint im Dateinamen sowie im
Info-Dialog.

## Funktionen

- Verbindung per Connection String auf Namespace-Ebene oder auf eine einzelne Queue/ein Topic
  (`EntityPath=…`), optional in den Java Preferences gemerkt
- Baumansicht mit Queues, Topics und Subscriptions inkl. Nachrichtenzähler (aktiv / DLQ), Filter
- Eigenschaften und Laufzeitwerte jeder Entity sowie des Namespace
- Queues, Topics und Subscriptions anlegen (inkl. SQL-Filter) und löschen
- Regeln einer Subscription anzeigen, SQL-Regeln anlegen und löschen
- Nachrichten senden: Body, Content Type, System-Properties, Application Properties, TTL,
  verzögerte Zustellung, mehrere Kopien
- Nachrichten und Dead-Letter-Nachrichten: Peek, Receive & Delete, ausgewählte löschen, Purge
- Dead-Letter: ausgewählte oder alle Nachrichten resubmitten
- Body-Anzeige mit JSON-Formatierung, Kopieren, „Als neue Nachricht senden“

## Schlüssel ohne Manage-Recht

Auch Namespace-Connection-Strings, deren SAS-Richtlinie nur **Send** und/oder **Listen** erlaubt, werden
unterstützt. Queues und Topics können damit nicht aufgelistet werden; die App verbindet sich trotzdem und
vorhandene Entities werden per Rechtsklick auf „Queues“/„Topics“ bzw. auf ein Topic → „Vorhandene …
hinzufügen…“ eingetragen. Bei gemerkter Verbindung werden diese Einträge mitgespeichert.

## Connection Strings mit EntityPath

Ist der Zugriff auf eine einzelne Queue oder ein Topic beschränkt, wird nur diese Entity angezeigt.
Was funktioniert, hängt von den Rechten der SAS-Richtlinie ab:

| Recht | Möglich |
|---|---|
| Send | Nachrichten senden |
| Listen | Peek, Empfangen, Löschen, Purge, DLQ (bei Topics: für deren Subscriptions) |
| Manage | zusätzlich Eigenschaften, Zähler, Regeln, Typ-Erkennung, Auflisten der Subscriptions |

Ohne Manage-Recht im Verbindungsdialog den **Entity-Typ** (Queue/Topic) wählen und bei Topics die
**Subscriptions** angeben (oder später per Rechtsklick auf das Topic „Vorhandene Subscription manuell
hinzufügen…“).

Technischer Hintergrund: Der `ServiceBusAdministrationClient` akzeptiert keinen `EntityPath` und signiert
Tokens immer für den Namespace. Für Entity-Verbindungen erzeugt `EntitySasCredential` deshalb SAS-Tokens
für `https://<namespace>/<entity>`.

## Bekannte Einschränkungen

- Aktive Nachrichten session-basierter Queues/Subscriptions können noch nicht gelesen werden
  (die DLQ funktioniert, Senden mit Session ID ebenfalls).
- Gezieltes Löschen/Resubmit sperrt Nachrichten kurzzeitig im Peek-Lock-Modus; der Delivery Count
  übersprungener Nachrichten steigt dabei. Es werden maximal 10.000 Nachrichten durchsucht.
- Keine Entra-ID-Anmeldung, keine Event Hubs, Relays oder Notification Hubs.

## App-Icon

Die PNGs unter `src/main/resources/com/github/hirtenfelder/jsbe/icons/` werden von `tools/IconGenerator.java`
(Java2D, ohne Abhängigkeiten) erzeugt:

```bash
java tools/IconGenerator.java src/main/resources/com/github/hirtenfelder/jsbe/icons
```

## Struktur

| Paket | Inhalt |
|---|---|
| `com.github.hirtenfelder.jsbe.model` | Datenklassen (EntityRef, MessageInfo, SendRequest, ConnectionInfo …) |
| `com.github.hirtenfelder.jsbe.service` | `ServiceBusService` – kapselt das Azure SDK (blockierend) |
| `com.github.hirtenfelder.jsbe.ui` | Hauptfenster, Detailansichten, Nachrichten-Browser |
| `com.github.hirtenfelder.jsbe.ui.dialogs` | Eingabedialoge |
| `com.github.hirtenfelder.jsbe.util` | Formatierung, Dauer-/Property-Parser, JSON-Formatierer |
