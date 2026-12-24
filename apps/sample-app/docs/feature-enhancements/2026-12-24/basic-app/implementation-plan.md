# Basic sample application: implementation plan

> Format: see [Feature enhancements README](../../README.md)

**Status:** done

Implements [feature-design.md](feature-design.md).

| Layer | Content | Status |
|---|---|---|
| 1 | Server: notes, settings, `tidy` job, tests | Done 2026-12-24 |
| 2 | Client core 1.1.0: a role for the jobs page's buttons | Done 2026-12-24 |
| 3 | `dev-gateway.mjs`, the stand-in for the gateway | Done 2026-12-24 |
| 4 | Board and Control SPAs | Done 2026-12-24 |
| 5 | The design's "done when" checks | See below |

## Running it

Once per machine:

1. `core/scripts/aster-create-dev-db-user`
2. Install the two libraries, each from its release tag. Server core 1.1.0: `mvn install` in `aster-parent`, `server-rules` and `server-core`,
   in this order. Client core 1.1.0: `npm ci` and `npm run release` in `core/client-core`.
3. `npm ci` in `sample-app-ui`

Then, with every command through `core/scripts/aster-env`:

| Folder | Command | Purpose |
|---|---|---|
| `sample-app-server` | `mvn package` | Tests and builds `target/app.jar` |
| `sample-app-server` | `java -jar target/app.jar --spring.profiles.active=dev` | The server, port 9101. Creates its schema, `aster_sample_app` |
| `sample-app-ui` | `npm run gateway` | A stand-in on port 9100, for working without the real gateway |
| `sample-app-ui` | `npm run start:board` | `http://localhost:4201/apps/sample-app/board/` |
| `sample-app-ui` | `npm run start:control` | `http://localhost:4202/apps/sample-app/control/` |
| `sample-app-ui` | `npm run build` | Both SPAs, into `dist/` |

The last two reload the browser after each change. They pass everything but their own SPA to port 9100, so the real gateway or the stand-in
must be running. In IntelliJ, the shared run configurations in `.run/` start all of it.

`/login` on either port changes who you are.

## Choices made while building

- **"Make next tidy run fail" is on the Settings page.** The Jobs page belongs to client core and has no place for an application's own buttons.
- **The strictest access is the default.** An endpoint that nobody wrote a rule for needs `operator`.
- **No `helper/` package and no `environments/`.** There was nothing to put in them: a VO is made from its entity, and addresses are relative.
- **`TestDb` is a copy** of the one in server core's tests. If a second application needs it, it moves to a library.
- Development needs no settings file of its own. The `dev` profile reads the database login from `~/.aster/dev-db.properties`.

## Checks

| # | "Done when" | Result |
|---|---|---|
| 1 | Both SPAs as guest, user and operator | Passed in the browser |
| 2 | Restart applies no migration twice and loses nothing | Passed |
| 3 | A changed setting applies without a restart | Passed |
| 4 | A failed run is in the history and the status file | Passed |
| 5 | A run cut off by a killed server is marked as interrupted | Passed |
| 6 | An `errorId` finds its line in the log | Passed |
| 7 | An API class that uses a repository fails the build | Passed |
| 8 | Memory use after an hour | 287 MB, and 317 MB at most, idle with a 256 MB heap limit |

All of it on MySQL. MariaDB is tested before the first deployment.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | Dev servers work with the real gateway |
| 3   | 2026-12-24 | Memory use |
