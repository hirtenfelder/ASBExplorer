# AGENTS.md – module `core`

Azure access, model and utilities – **no UI code** (shared by `desktop` and `intellij-plugin`).
The unit tests of the project live here. General rules: see the root `AGENTS.md`.

## Key technical decisions

- **Entity-scoped connection strings (`EntityPath`)**: the admin client rejects `EntityPath` and signs tokens
  for the namespace → `EntitySasCredential` creates SAS tokens for `https://<host>/<entity>`.
- **Keys without the Manage right**: listing returns 401 → `Snapshot.listingDenied`; entities are added
  manually and stored with the connection. Both UIs show hints for properties/rules instead of error dialogs.
