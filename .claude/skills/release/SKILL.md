---
name: release
description: Prepare a new version of ASB Explorer – bump the version, update the README download links and third-party notices, build and verify. Use when the user wants to create a new version or release (e.g. "make version 1.1.0").
---

# Prepare a release

Goal: afterwards the maintainer publishes a GitHub release with tag `release/<version>`; the workflow
`.github/workflows/installers.yml` builds the DMG, MSI, DEB/RPM (x64 + ARM64) and the plugin ZIP and attaches
them to the release.

## Steps

1. **Version** in the root `build.gradle.kts` (`allprojects { version = "X.Y.Z" }`).
   macOS requires the first number to be ≥ 1. A suffix such as `-SNAPSHOT` ends up in the file names;
   `jpackage` only uses the numeric part.
2. **README.md** – download section:
   - “Current version **X.Y.Z**” and all file names `ASBExplorer-X.Y.Z-…`, `ASBExplorer-IntelliJ-X.Y.Z.zip`.
   - Links in the format `https://github.com/hirtenfelder/ASBExplorer/releases/download/release%2FX.Y.Z/<file>`
     (ask the user if a different tag scheme is used).
   - Update other examples that contain a concrete version (install commands, `java -jar …`).
3. **THIRD-PARTY-NOTICES.md**: “This list reflects version X.Y.Z”. If dependencies changed, regenerate the
   list (resolved artifacts of `fatJarBase` + `javafxMacAarch64`, licenses from the POMs in the Gradle cache).
4. **Build and verify**:
   ```bash
   ./gradlew clean build :desktop:fatJars :intellij-plugin:buildPlugin
   ./gradlew :desktop:jpackage -PinstallerType=app-image -PwithoutPlugin   # launcher test
   ```
   - All tests green; the manifest (`Implementation-Version`) and `plugin.xml` (`<version>`) show X.Y.Z.
   - Start the app-image launcher: “Unable to open DISPLAY” counts as success on machines without a display.
5. **Do not commit, push or publish the release yourself** unless explicitly asked. Tell the user the next steps:
   1. Commit and push (or open a pull request – the workflow then builds all packages as artifacts).
   2. Publish a GitHub release with tag `release/X.Y.Z`.
   3. After a few minutes all 7 files are attached; then check the README links
      (`curl -I` on each link → 302 expected).

## Notes

- Naming rules and IDs that must never change: see `CLAUDE.md` (sections “Naming rules” and
  “IDs that must NEVER change”).
- Fat JARs are no longer linked in the README; they are only an intermediate build step.
