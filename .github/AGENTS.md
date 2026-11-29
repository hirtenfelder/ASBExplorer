# AGENTS.md – GitHub Actions

## `workflows/installers.yml` (“Release packages”)

- Jobs: DMG (`macos-15`), MSI (`windows-latest`), DEB/RPM (`ubuntu-latest`, `ubuntu-24.04-arm`), plugin ZIP.
- Triggers: release published → packages attached to the release (`gh release upload`); `pull_request` to
  `main` and `workflow_dispatch` → workflow artifacts (kept 14 days). “Run workflow” only appears once the
  file is on `main`.
- Action versions: checkout v7, setup-java v6, upload-artifact v7, **setup-gradle deliberately v5** (v6 requires
  accepting proprietary Gradle Terms of Use – pending decision by the maintainer).
- Do not use self-hosted runners (public repository).
