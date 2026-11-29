# AGENTS.md – module `desktop`

JavaFX app (`App`, `Launcher`, `ui/…`), fat JARs (Shadow), installers (`jpackage`).
General rules (names, IDs that must never change): see the root `AGENTS.md`.

## Key technical decisions

- **One fat JAR per platform**, because JavaFX ships native libraries per OS/architecture (mac and
  mac-aarch64 collide in a single JAR). JavaFX variants are resolved via Gradle attributes (OS/arch), not
  classifiers. `Launcher` does not extend `Application` so the app starts without a module path.
- **Remembered connection**: stored in Java preferences; when the Java package is renamed, add the old
  preferences node to `LEGACY_PREFERENCE_NODES` (`MainWindow`).
- **Installers (`jpackage`)**: only build for the OS they run on. macOS requires a version ≥ 1.0.0 (first
  number must not be 0). Windows: WiX 5 (`wix` + Util/UI extensions), per-user installation. Linux: GTK 3
  declared as dependency (`libgtk-3-0 | libgtk-3-0t64` / `gtk3`), needs `fakeroot`/`rpmbuild`. Runtime =
  default module set (~136 MB). Installers are **not signed** (macOS 15+: System Settings → “Open Anyway”).
- **Icons**: `tools/IconGenerator.java` (Java2D) generates the PNGs (16–1024) and
  `src/packaging/app.icns` / `app.ico`.

## Testing

- The JavaFX UI cannot start in the maintainer's workstation (no display, no GTK/Pango): a launcher test
  ending with “Unable to open DISPLAY” counts as success. The maintainer tests on macOS (Apple Silicon).
