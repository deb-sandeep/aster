# Server core foundation: implementation plan

> Format: see [Feature enhancements README](../../README.md)

**Status:** done, released as 1.0.0. Tested on MySQL. Not yet run on MariaDB.

Implements [feature-design.md](feature-design.md). Every layer ends with `aster-env mvn verify` passing.

| Layer | Content | Status |
|---|---|---|
| 1 | `aster-parent`, API responses and errors, request ID, logging, current user | Done 2026-12-24 |
| 2 | Database: driver check, defaults, two-pass migrations | Done 2026-12-24 |
| 3 | `NVPConfig` | Done 2026-12-24 |
| 4 | `ClientDataStore` | Done 2026-12-24 |
| 5 | Jobs | Done 2026-12-24 |
| 6 | Manifest schema, architecture rules, release 1.0.0 | Done 2026-12-24 |

## Layers

### 1. Foundation

- `aster-parent`: versions, Lombok, and a rule that stops the build on any Java but 25.
- `AsterDefaults`: checks required settings and supplies defaults before logging starts. An application's own
  settings override them.
- `ApiExceptionHandler`: the only place that turns exceptions into responses.
- `RequestIdFilter`: accepts an ID of up to 32 letters, digits and hyphens. Anything else is replaced, since it goes into the log.
- `HeaderCurrentUser`: reads the gateway's headers, or the development user in the `dev` profile.
- Tests call a running server over HTTP. The test application sits outside core's package and only adds the dependency.
- Checked by launching a real server: it listens on `127.0.0.1` only, writes to its log file and not the console, and refuses to start
  without `aster.home` or with the `dev` profile in a release folder.
- Memory just after start, without a database: about 300 MB with a 256 MB heap limit.

### 2. Database

- One driver (MariaDB's) and one Hibernate dialect (MySQL's) for both databases. Works on MySQL 8.4; to be checked on the server's MariaDB
  before the first deployment.
- `V1__core_tables.sql`, run before the application's own migrations and with its own history table.
- Core's entities and repositories are registered without the application doing anything.
- Tests: an empty schema, a schema that already has tables, and a second start.
- Tests read the login from `~/.aster/dev-db.properties`, and refuse any schema whose name doesn't end in `_test`.

### 3. NVPConfig

- Port the SConsoleNxt classes, with the changes in the design.
- Tests: defaults created on first use, fields updated only after a commit, listeners, conversions, concurrent first use.

### 4. ClientDataStore

- Port the entity, repository and API, and add `Shared` and `Personal`. Logic moves from the helper to a service.
- Tests: scopes kept apart, case-insensitive names, super clusters, two writers creating the same key.

### 5. Jobs

- Port of CapitalystServer's framework: configuration, state, history, search and manual runs. Adds the status file.
- Tests: state per job, checkpoints, failures and errors, overlap, a real schedule, search and delete, interrupted runs, mistakes in the
  setup, external override of one setting.

### 6. Release

- `core/contract/app.schema.json`, tested with valid and invalid manifests.
- The architecture rules go in a separate `server-rules` artifact, so ArchUnit doesn't end up in deployed servers.
- `api-changes.md` describes the public surface of 1.0.0.
- Build order for a release: `aster-parent`, `server-rules`, `server-core`, each with `mvn install`.
- The tests run in two processes, each with its own schemas and files.
- Checked with a throwaway application that uses only the released libraries.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version; layer 1 done |
| 2   | 2026-12-24 | Layers 2 to 4 done |
| 3   | 2026-12-24 | Layer 5 done |
| 4   | 2026-12-24 | One library instead of two |
| 5   | 2026-12-24 | Layer 6 done |
| 6   | 2026-12-24 | `server-core-test` renamed to `server-rules` |
