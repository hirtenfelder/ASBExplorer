# ASB Explorer

**The Azure Service Bus Explorer**

ASB Explorer is a lightweight, cross-platform Azure Service Bus explorer for macOS, Linux and Windows. Built with JavaFX: browse queues, topics and subscriptions, send, peek and purge messages, resubmit dead-letters, and connect with namespace or entity-scoped connection strings, even without the Manage right. Inspired by the [Service Bus Explorer](https://github.com/paolosalvatori/servicebusexplorer).

Also available as an **IntelliJ plugin** with its own tool window, so you can work with your queues and topics right inside the IDE – including remote development setups. Install it directly from the
[JetBrains Marketplace](https://plugins.jetbrains.com/plugin/36538-asb-explorer).

![ASB Explorer](desktop/src/main/resources/com/github/hirtenfelder/asbexplorer/icons/app-128.png)

## Download

Installers and the IntelliJ plugin are available under
[Releases](https://github.com/hirtenfelder/ASBExplorer/releases/latest). The installers include
their own Java runtime – **no Java installation is required**. The IntelliJ plugin can also be installed
directly from the [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/36538-asb-explorer).

Current version **1.0.0**:

| Platform | Download |
|---|---|
| macOS, Apple Silicon (M1/M2/M3/M4) | [ASBExplorer-1.0.0-mac-aarch64.dmg](https://github.com/hirtenfelder/ASBExplorer/releases/download/release%2F1.0.0/ASBExplorer-1.0.0-mac-aarch64.dmg) |
| Windows, x64 | [ASBExplorer-1.0.0-win-x64.msi](https://github.com/hirtenfelder/ASBExplorer/releases/download/release%2F1.0.0/ASBExplorer-1.0.0-win-x64.msi) |
| Linux, x64 – Debian, Ubuntu, Mint, … | [ASBExplorer-1.0.0-linux-x64.deb](https://github.com/hirtenfelder/ASBExplorer/releases/download/release%2F1.0.0/ASBExplorer-1.0.0-linux-x64.deb) |
| Linux, x64 – Fedora, openSUSE, RHEL, … | [ASBExplorer-1.0.0-linux-x64.rpm](https://github.com/hirtenfelder/ASBExplorer/releases/download/release%2F1.0.0/ASBExplorer-1.0.0-linux-x64.rpm) |
| Linux, ARM64 – Debian, Ubuntu, Raspberry Pi OS, … | [ASBExplorer-1.0.0-linux-aarch64.deb](https://github.com/hirtenfelder/ASBExplorer/releases/download/release%2F1.0.0/ASBExplorer-1.0.0-linux-aarch64.deb) |
| Linux, ARM64 – Fedora, openSUSE, RHEL, … | [ASBExplorer-1.0.0-linux-aarch64.rpm](https://github.com/hirtenfelder/ASBExplorer/releases/download/release%2F1.0.0/ASBExplorer-1.0.0-linux-aarch64.rpm) |
| IntelliJ plugin (IDE 2026.3+) | [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/36538-asb-explorer) or [ASBExplorer-IntelliJ-1.0.0.zip](https://github.com/hirtenfelder/ASBExplorer/releases/download/release%2F1.0.0/ASBExplorer-IntelliJ-1.0.0.zip) |

### Installation

**macOS** – open the DMG and drag **ASB Explorer** into the *Applications* folder. The app is not
signed and notarized by Apple, so macOS reports on first launch that it cannot check the app for malware.
To open it anyway (macOS 15 Sequoia and newer):

1. Start the app once and close the message with **Done**.
2. Open **System Settings → Privacy & Security**, scroll down and click **Open Anyway** next to
   *“ASB Explorer” was blocked*.
3. Confirm with your password or Touch ID – from then on the app starts normally.

Alternatively remove the download quarantine flag once in the terminal:
`xattr -dr com.apple.quarantine "/Applications/ASB Explorer.app"`

**Windows** – run the MSI. It installs for the current user (no administrator rights needed) and creates a
start menu entry and a desktop shortcut. If SmartScreen warns about an unknown publisher, choose
**More info → Run anyway**. Newer versions replace older ones automatically.

**Linux** – install the package with your package manager; GTK 3 is installed automatically if missing:

```bash
sudo apt install ./ASBExplorer-1.0.0-linux-x64.deb   # Debian, Ubuntu, …
sudo dnf install ./ASBExplorer-1.0.0-linux-x64.rpm   # Fedora, RHEL, …
```

The application is then available in the menu under *Development* (installed to `/opt/asbexplorer`).

**IntelliJ plugin** – **Settings → Plugins → Marketplace**, search for **ASB Explorer** and click
**Install**; alternatively **⚙️ → Install Plugin from Disk…** with the ZIP file, see
[Installing the plugin](#installing-the-plugin).

## User interface

ASB Explorer comes in two variants that share the same core and offer the same features: a
standalone desktop application (JavaFX) and an IntelliJ plugin. Both show the namespace as a tree
of queues, topics and subscriptions and the details of the selected entity next to it.

### Desktop application

After startup, the main window opens together with the connect dialog. Once connected, the tree on the
left shows queues, topics and subscriptions (including a filter field); the right side shows the details
of the selected entity with its properties, messages and dead-letter queue.

In the connect dialog, enter the **connection string**, either at namespace level or limited to a single
queue or topic (`EntityPath=…`). For limited connection strings without the Manage right you can also
specify the **entity type** and known **subscriptions**. **Remember connection** saves the connection
for the next start.

![Main window with connect dialog](jsbemac.png)

### IntelliJ Plugin

The plugin adds an **ASB Explorer** tool window to the right side of the IDE. The toolbar at the top
connects and disconnects, refreshes the tree and creates new queues and topics. **Connect…** opens a list
of saved connections plus **New Connection…**; saved connection strings are kept encrypted in the IDE
password safe, so you only enter them once.

The upper part shows the namespace with its queues, topics and subscriptions, filterable by name. Next to
each queue and subscription you see the number of active messages and the dead-letter count, which turns
red as soon as messages end up in the dead-letter queue. Right-click an entry to send a message, create a
subscription, delete an entity or – for keys without the Manage right – add existing entities by name.

The lower part shows the selected entity with the tabs **Properties**, **Rules** (subscriptions only),
**Messages** and **Dead-letter**. In the message tabs you can peek, receive and delete, delete selected
messages, purge the queue and – in the dead-letter tab – resubmit messages to their original queue or
topic. The message body opens in an IDE editor with JSON highlighting; **Send as New Message…** uses the
selected message as a template.

The screenshot shows the dead-letter queue of a queue with ten peeked messages and the formatted JSON body
of the selected message:

![IntelliJ plugin tool window showing dead-letter messages](jsbeijp.png)

## Running from source

```bash
./gradlew :desktop:run
```

In IntelliJ: load `build.gradle.kts` as a Gradle project and run the Gradle task `desktop > application > run`.

## Building executable JARs (fat JARs)

A fat JAR contains all dependencies (Azure SDK, JavaFX) and starts with `java -jar`. Because JavaFX ships
native libraries per operating system and processor, there is a separate JAR per platform. All variants
can be built on any system, e.g. the Mac JARs on Linux as well.

**Build requirement:** JDK 25. Gradle itself is downloaded automatically by the wrapper (`./gradlew`).

### All platforms

```bash
./gradlew fatJars
```

### Individual platforms

| Platform | Gradle task | Output in `build/libs/` |
|---|---|---|
| macOS, Apple Silicon (M1/M2/M3/M4) | `./gradlew fatJarMacAarch64` | `ASBExplorer-<version>-mac-aarch64.jar` |
| macOS, Intel | `./gradlew fatJarMacX64` | `ASBExplorer-<version>-mac-x64.jar` |
| Linux, x86-64 | `./gradlew fatJarLinux` | `ASBExplorer-<version>-linux-x64.jar` |
| Linux, ARM64 (e.g. Raspberry Pi) | `./gradlew fatJarLinuxAarch64` | `ASBExplorer-<version>-linux-aarch64.jar` |
| Windows, x86-64 | `./gradlew fatJarWin` | `ASBExplorer-<version>-win-x64.jar` |

Tasks can be combined, e.g. `./gradlew fatJarMacAarch64 fatJarMacX64 fatJarLinux`.
In IntelliJ, the tasks are listed in the Gradle tool window under **Tasks → distribution**.

> A plain `./gradlew build` only produces the slim `ASBExplorer-<version>.jar` without
> dependencies and without a main class – it is **not** directly executable.

### Running a fat JAR

A Java 25 runtime (JRE or JDK) is sufficient, e.g. [Eclipse Temurin](https://adoptium.net/).

**macOS** – check the architecture first: `uname -m` prints `arm64` (Apple Silicon → `mac-aarch64`)
or `x86_64` (Intel → `mac-x64`).

```bash
java -jar ASBExplorer-1.0.0-mac-aarch64.jar
```

If macOS blocks a downloaded JAR, run:
`xattr -d com.apple.quarantine ASBExplorer-1.0.0-mac-aarch64.jar`

**Linux** – requires a graphical desktop as well as GTK 3 and Pango (usually present on desktop
distributions, otherwise e.g. `sudo apt install libgtk-3-0 libpango-1.0-0`):

```bash
java -jar ASBExplorer-1.0.0-linux-x64.jar
```

The warning `Unsupported JavaFX configuration: classes were loaded from 'unnamed module'` is normal for
fat JARs and can be ignored.

### Version

The version number is defined in the root `build.gradle.kts` (`version = "…"`) and applies to all
modules. It appears in the file names, in the About dialog and as the plugin version.

## Installers (DMG, MSI, DEB, RPM)

Native installers bundle their own Java runtime – users do not need to install Java. They are built with
`jpackage`, which only builds for the operating system it runs on, so the installers are created by the
GitHub Actions workflow [`installers.yml`](.github/workflows/installers.yml) on GitHub-hosted runners:

| Installer | Runner | Output |
|---|---|---|
| macOS, Apple Silicon | `macos-15` | `ASBExplorer-<version>-mac-aarch64.dmg` |
| Windows, x64 | `windows-latest` (with WiX Toolset 5) | `ASBExplorer-<version>-win-x64.msi` |
| Linux, x64 – Debian, Ubuntu, … | `ubuntu-latest` | `ASBExplorer-<version>-linux-x64.deb` |
| Linux, x64 – Fedora, openSUSE, RHEL, … | `ubuntu-latest` | `ASBExplorer-<version>-linux-x64.rpm` |
| Linux, ARM64 – Debian, Ubuntu, Raspberry Pi OS, … | `ubuntu-24.04-arm` | `ASBExplorer-<version>-linux-aarch64.deb` |
| Linux, ARM64 – Fedora, openSUSE, RHEL, … | `ubuntu-24.04-arm` | `ASBExplorer-<version>-linux-aarch64.rpm` |
| IntelliJ plugin | `ubuntu-latest` | `ASBExplorer-IntelliJ-<version>.zip` |

- **Publishing a release** on GitHub runs the workflow and attaches all installers and the plugin to the
  release – nothing has to be uploaded manually.
- **Actions → Release packages → Run workflow** builds them manually; they are then available as artifacts of
  the workflow run.

Locally, the installer for the current operating system can be built with:

```bash
./gradlew :desktop:jpackage                            # DMG on macOS, MSI on Windows, DEB on Linux
./gradlew :desktop:jpackage -PinstallerType=rpm        # RPM on Linux (requires rpmbuild)
./gradlew :desktop:jpackage -PinstallerType=app-image  # application directory only, for testing
# -> desktop/build/jpackage/dist/
```

Notes:

- macOS installers require a version of at least `1.0.0` (jpackage does not allow `0` as first number).
- The Windows installer installs per user (no administrator rights needed) and creates a start menu entry
  and a desktop shortcut. Newer versions replace older ones automatically.
- The Linux packages install the application to `/opt/asbexplorer`, add a menu entry and
  declare GTK 3 (required by JavaFX) as dependency. Install with e.g.
  `sudo apt install ./ASBExplorer-<version>-linux-x64.deb` or
  `sudo dnf install ./ASBExplorer-<version>-linux-x64.rpm`. Building them requires `fakeroot`
  (DEB) and `rpmbuild` (RPM).
- The installers are **not signed**. On macOS, allow the app once via **System Settings → Privacy &
  Security → Open Anyway** (see [Installation](#installation)); on Windows, SmartScreen may show a
  warning – choose **More info → Run anyway**.

## IntelliJ plugin

The same functionality is available as an IntelliJ plugin with an **ASB Explorer** tool window (right side
of the IDE). It runs inside the IDE – including remote development setups such as Cloud Workstations,
where the desktop app cannot open a window.

Differences to the desktop app:

- Several connections can be saved; the connection strings are stored encrypted in the **IDE password
  safe** (system keychain), not in plain text.
- Message bodies are shown in an IDE editor with JSON highlighting.
- Errors and confirmations appear as IDE notifications.

**Requirements:** IntelliJ-based IDE 2026.3 (build 263) or newer.

### Building the plugin

```bash
./gradlew :intellij-plugin:buildPlugin
# -> intellij-plugin/build/distributions/ASBExplorer-IntelliJ-<version>.zip
```

The build uses a local IntelliJ installation as platform if one exists at `/opt/ideaIU` (path can be
changed with `-PideaPath=/path/to/idea`), otherwise IntelliJ IDEA 2026.3 is downloaded.
`./gradlew :intellij-plugin:verifyPlugin` runs the JetBrains Plugin Verifier against the same IDE.
For releases, the plugin is built automatically by the [release workflow](#installers-dmg-msi-deb-rpm).

### Installing the plugin

1. **From the JetBrains Marketplace (recommended):** **Settings → Plugins → Marketplace**, search for
   **ASB Explorer** and click **Install** – or use **Install to IDE** on the
   [plugin page](https://plugins.jetbrains.com/plugin/36538-asb-explorer). Updates are then offered by the IDE automatically.

   **From disk:** **Settings → Plugins → ⚙️ → Install Plugin from Disk…** and select the ZIP file from the
   [Releases](https://github.com/hirtenfelder/ASBExplorer/releases/latest).
2. Open the **ASB Explorer** tool window and click **Connect…**.

With remote development (JetBrains Gateway, Cloud Workstations), install the plugin on the **host**
(the plugin settings offer a separate section for host plugins).

## Features

- Connect via connection string at namespace level or to a single queue/topic (`EntityPath=…`),
  optionally saved in the Java preferences
- Tree view of queues, topics and subscriptions including message counts (active / DLQ), filter
- Properties and runtime information of every entity and of the namespace
- Create (including SQL filter) and delete queues, topics and subscriptions
- Show subscription rules, create and delete SQL rules
- Send messages: body, content type, system properties, application properties, TTL,
  delayed delivery, multiple copies
- Messages and dead-letter messages: peek, receive & delete, delete selected, purge
- Dead-letter queue: resubmit selected or all messages
- Body view with JSON formatting, copy, “Send as new message”

## Keys without the Manage right

Namespace connection strings whose SAS policy only allows **Send** and/or **Listen** are supported as well.
Queues and topics cannot be listed with such a key; the app connects anyway, and existing entities are
added by right-clicking “Queues”/“Topics” or a topic → “Add existing …”. If the connection is saved,
these entries are saved as well.

## Connection strings with EntityPath

If access is limited to a single queue or topic, only this entity is shown. What works depends on the
rights of the SAS policy:

| Right | Possible |
|---|---|
| Send | Send messages |
| Listen | Peek, receive, delete, purge, DLQ (for topics: for their subscriptions) |
| Manage | Additionally properties, counts, rules, type detection, listing subscriptions |

Without the Manage right, select the **entity type** (queue/topic) in the connect dialog and, for topics,
enter the **subscriptions** (or later right-click the topic → “Add existing subscription…”).

Technical background: the `ServiceBusAdministrationClient` does not accept an `EntityPath` and always signs
tokens for the namespace. For entity connections, `EntitySasCredential` therefore creates SAS tokens for
`https://<namespace>/<entity>`.

## Known limitations

- Active messages of session-enabled queues/subscriptions cannot be read yet
  (the DLQ works, as does sending with a session ID).
- Deleting/resubmitting specific messages briefly locks messages in peek-lock mode; the delivery count of
  skipped messages increases. At most 10,000 messages are scanned.
- No Entra ID sign-in, no Event Hubs, Relays or Notification Hubs.

## App icon

The PNGs under `desktop/src/main/resources/com/github/hirtenfelder/asbexplorer/icons/` and the installer icons
`desktop/src/packaging/app.icns` (macOS) and `app.ico` (Windows) are generated by
`tools/IconGenerator.java` (Java2D, no dependencies):

```bash
java tools/IconGenerator.java desktop/src/main/resources/com/github/hirtenfelder/asbexplorer/icons desktop/src/packaging
```

## Structure

| Module | Contents |
|---|---|
| `core` | Azure Service Bus access, data model and utilities – no UI |
| `desktop` | Standalone JavaFX application including the fat JAR tasks |
| `intellij-plugin` | IntelliJ plugin (tool window, dialogs, password safe integration) |

| Package | Contents |
|---|---|
| `com.github.hirtenfelder.asbexplorer.model` | Data classes (EntityRef, MessageInfo, SendRequest, ConnectionInfo …) |
| `com.github.hirtenfelder.asbexplorer.service` | `ServiceBusService` – wraps the Azure SDK (blocking) |
| `com.github.hirtenfelder.asbexplorer.ui` | Main window, detail views, message browser |
| `com.github.hirtenfelder.asbexplorer.ui.dialogs` | Input dialogs |
| `com.github.hirtenfelder.asbexplorer.util` | Formatting, duration/property parsers, JSON formatter, error messages |
| `com.github.hirtenfelder.asbexplorer.intellij` | IntelliJ plugin: tool window, explorer, message browser, connection store |

## License

This project is licensed under the [MIT License](LICENSE).

The fat JARs and the plugin bundle third-party libraries under their own licenses, among others the Azure SDK for Java
(MIT), Netty, Jackson and Reactor (Apache 2.0) and OpenJFX (GPL v2 with Classpath Exception). See
[THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for the complete list. Both files are also included in
the fat JARs under `META-INF/ASBExplorer-LICENSE` and
`META-INF/ASBExplorer-THIRD-PARTY-NOTICES.md`.
