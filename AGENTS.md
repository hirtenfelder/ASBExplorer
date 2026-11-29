# AGENTS.md – ASB Explorer

Project knowledge for AI coding agents (format: [AGENTS.md](https://agents.md), read by Junie, Codex,
Copilot, Cursor, …; Claude Code imports it via `CLAUDE.md`). End-user documentation lives in `README.md`;
this file records decisions, conventions and pitfalls that are not obvious from the code.

**Keep this file up to date.** Whenever a change affects anything described here – names, IDs, versions,
module structure, build commands, workflow, release procedure, key decisions or open topics – update the
corresponding section of this file (and `.claude/skills/release/SKILL.md` if the release procedure changes)
in the same task, and mention it in the summary. Remove entries that are no longer true.
Shared project knowledge belongs here, not in `CLAUDE.md` (that file only imports this one plus
Claude-specific additions).

## Product

**ASB Explorer – The Azure Service Bus Explorer.** Cross-platform explorer for Azure Service Bus (queues,
topics, subscriptions, rules, messages, dead-letter queues), inspired by the Service Bus Explorer by Paolo
Salvatori (his name must **not** appear in the app itself, only as a link in the README).
Two variants with the same features: a desktop app (JavaFX) and an IntelliJ plugin (Swing tool window).
License: MIT, copyright Raphael Hirtenfelder. GitHub: `github.com/hirtenfelder/ASBExplorer`.

### Naming rules (important)

- **Display name with a space: “ASB Explorer”** – wherever people read it: window title, About dialog,
  plugin name, tool window, notification group, installer app name (`ASB Explorer.app`), README.
- **Subtitle: “The Azure Service Bus Explorer”** – wherever possible (window title while not connected,
  About dialog, plugin description, JAR manifest, installer description, README).
- **Technical names without a space: `ASBExplorer` / `asbexplorer`** – file names
  (`ASBExplorer-<version>-<platform>.<ext>`, `ASBExplorer-IntelliJ-<version>.zip`), repository URL,
  Java package `com.github.hirtenfelder.asbexplorer`, Linux package `asbexplorer` (`/opt/asbexplorer`),
  Gradle project name, `META-INF/ASBExplorer-LICENSE`.
- Former names: JServicebusExplorer → JServiceBusExplorer → ASBora → ASBExplorer; packages
  `de.jsbe` → `com.github.hirtenfelder` → `.jsbe` → `.asbora` → `.asbexplorer`. The maintainer's local
  project folder is still called `JServicebusExplorer`.

### IDs that must NEVER change (updates / stored data)

| What | Value | Where |
|---|---|---|
| Plugin ID | `com.github.hirtenfelder.jsbe` | `intellij-plugin/.../plugin.xml` |
| macOS bundle ID | `com.github.hirtenfelder.jsbe` | `desktop/build.gradle.kts` (`--mac-package-identifier`) |
| Windows upgrade UUID | `94c9f297-4e59-476d-954f-08ceda05b04b` | `desktop/build.gradle.kts` (`--win-upgrade-uuid`) |
| Plugin connections | `@State(name = "JServiceBusExplorerConnections")`, file `jservicebus-explorer.xml` | `ConnectionStore` |
| Password safe key | `CREDENTIAL_SUBSYSTEM = "JServiceBus Explorer"` | `ConnectionStore` |

When renaming the Java package again: add the old preferences node to `LEGACY_PREFERENCE_NODES`
(`MainWindow`), otherwise the desktop app loses the remembered connection.

## Structure

Gradle multi-project (Kotlin DSL), Java 25 (toolchain), Gradle 9.8.2.

| Module | Contents |
|---|---|
| `core` | Azure access (`ServiceBusService`), model (`EntityRef`, `MessageInfo`, `ConnectionInfo`, …), utilities (`Formats`, `JsonPretty`, `Errors`) – no UI; the unit tests live here |
| `desktop` | JavaFX app (`App`, `Launcher`, `ui/…`), fat JARs (Shadow), installers (`jpackage`) |
| `intellij-plugin` | IntelliJ plugin (`ExplorerPanel`, `ConnectionStore`, `Background`, `dialogs/…`) |

Versions: JavaFX 27.0.1 (includes a headless platform), azure-messaging-servicebus 7.19.1, Shadow 9.6.1,
IntelliJ Platform Gradle Plugin 2.20.1, target IDE IntelliJ 2026.3 (`sinceBuild = 263`, JBR 25).
The project version is defined once in the root `build.gradle.kts` (`allprojects { version = … }`).

Languages: **UI and README in English**; code comments and Javadoc are currently in German.

## Build commands

```bash
./gradlew build                                  # all modules + 30 tests
./gradlew :desktop:run                           # desktop app (needs a display)
./gradlew fatJars                                # 5 fat JARs: mac-aarch64, mac-x64, win-x64, linux-x64, linux-aarch64
./gradlew :desktop:jpackage [-PinstallerType=dmg|msi|deb|rpm|app-image]   # installer for the build OS
./gradlew :intellij-plugin:buildPlugin           # -> intellij-plugin/build/distributions/*.zip
./gradlew :intellij-plugin:verifyPlugin          # JetBrains Plugin Verifier (downloads ~1.3 GB to ~/.pluginVerifier)
./gradlew <task> -PwithoutPlugin                 # exclude the plugin module (no IntelliJ download)
```

## Key technical decisions

- **One fat JAR per platform**, because JavaFX ships native libraries per OS/architecture (mac and
  mac-aarch64 collide in a single JAR). JavaFX variants are resolved via Gradle attributes (OS/arch), not
  classifiers. `Launcher` does not extend `Application` so the app starts without a module path.
- **Entity-scoped connection strings (`EntityPath`)**: the admin client rejects `EntityPath` and signs tokens
  for the namespace → `EntitySasCredential` creates SAS tokens for `https://<host>/<entity>`.
- **Keys without the Manage right**: listing returns 401 → `Snapshot.listingDenied`; entities are added
  manually and stored with the connection. Properties/rules show hints instead of error dialogs.
- **Plugin**: the Azure SDK uses `ServiceLoader` → background tasks set the plugin class loader as context
  class loader (`Background.withPluginClassLoader`). Connection strings live in the IDE `PasswordSafe`.
  Action `update()` runs on BGT (fields are `volatile`). Plugin icon: `META-INF/pluginIcon.svg` (40×40).
- **Installers (`jpackage`)**: only build for the OS they run on. macOS requires a version ≥ 1.0.0 (first
  number must not be 0). Windows: WiX 5 (`wix` + Util/UI extensions), per-user installation. Linux: GTK 3
  declared as dependency (`libgtk-3-0 | libgtk-3-0t64` / `gtk3`), needs `fakeroot`/`rpmbuild`. Runtime =
  default module set (~136 MB). Installers are **not signed** (macOS 15+: System Settings → “Open Anyway”).
- **Icons**: `tools/IconGenerator.java` (Java2D) generates the PNGs (16–1024) and
  `desktop/src/packaging/app.icns` / `app.ico`. The plugin SVGs (tool window, tree nodes) are hand-written.

## GitHub Actions: `.github/workflows/installers.yml` (“Release packages”)

- Jobs: DMG (`macos-15`), MSI (`windows-latest`), DEB/RPM (`ubuntu-latest`, `ubuntu-24.04-arm`), plugin ZIP.
- Triggers: release published → packages attached to the release (`gh release upload`); `pull_request` to
  `main` and `workflow_dispatch` → workflow artifacts (kept 14 days). “Run workflow” only appears once the
  file is on `main`.
- Action versions: checkout v7, setup-java v6, upload-artifact v7, **setup-gradle deliberately v5** (v6 requires
  accepting proprietary Gradle Terms of Use – pending decision by the maintainer).
- Do not use self-hosted runners (public repository).

## Releases

- Tags are named **`release/X.Y.Z`** → README download links: `…/releases/download/release%2FX.Y.Z/<file>`.
- The README download section links to the **installers and the plugin**, not to the fat JARs.
- Procedure: see `.claude/skills/release/SKILL.md` (Claude Code skill `release`; plain Markdown, other
  agents can follow it too).

## Documentation

- Maintain `THIRD-PARTY-NOTICES.md` from the resolved dependencies of the `fatJar*` tasks (versions and
  licenses from the POMs); installers additionally contain the OpenJDK runtime (GPLv2 + Classpath Exception).
- Screenshots (`jsbe.png`, `jsbe2.png`, `jsbemac.png`, `jsbeijp.png`): **no real connection or queue names**;
  instead of blacking them out, use fictional names (`contoso-demo.servicebus.windows.net`,
  `contoso.orders`, …). Some images still show former app names.

## Maintainer environment (pitfalls)

- Development happens in a **Google Cloud Workstation** (IntelliJ remote development, host IDE at
  `/opt/ideaIU`): no display, no GTK/Pango, no sudo → the JavaFX UI cannot start there (a launcher test ending
  with “Unable to open DISPLAY” counts as success). Loading native libraries via `LD_LIBRARY_PATH` is blocked.
- The plugin module builds against the local IDE `/opt/ideaIU` if present (override with `-PideaPath`),
  otherwise IntelliJ IDEA 2026.3 is downloaded.
- The desktop app is tested by the maintainer on macOS (Apple Silicon); the plugin in the workstation.

## Open topics / ideas

- Code signing / notarization (Apple Developer ID, Windows code signing) in the workflow
- DMG for Intel Macs, Flatpak, optionally attach fat JARs to releases, slimmer jlink runtime
- Reading active messages of session-enabled queues (currently DLQ only), typed application properties
- Re-take or rename the screenshots with the current name “ASB Explorer”
