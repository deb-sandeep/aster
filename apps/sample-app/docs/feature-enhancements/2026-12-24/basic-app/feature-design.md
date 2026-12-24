# Basic sample application

> Format: see [Feature enhancements README](../../README.md)

**Status:** built. See the [implementation plan](implementation-plan.md).

A small notes board that uses every part of the two core libraries. It is a test bed for the platform and the pattern for
new applications, so it follows every rule in section 8 of the [platform design](../../../../../../docs/design.md) strictly.

## Scope

| Step 1 (this feature) | Later features |
|---|---|
| Runs on a development machine, without a gateway | Check that it can reach another machine (step 3) |
| `board` and `control` SPAs | Live-updating page (step 6) |
| Notes, settings, client data, one job | "Crash" and "become unhealthy" buttons (step 6) |

## What it does

**Board** is open to everyone. It lists notes, and anyone can add one or mark it done.

**Control** needs login:

| Page | Shows | Action needing `operator` |
|---|---|---|
| Settings | Maximum number of open notes, days to keep finished notes | Change a value, or make the next `tidy` run fail |
| Jobs | The `tidy` job and its recent runs. This is client core's page | Run now, delete history |

The `tidy` job runs nightly and deletes notes that were finished more than the configured number of days ago.

| Core feature | Used by |
|---|---|
| Errors | Empty note text (400), unknown note (404), too many open notes (409) |
| Current user | A note records its author's name, or "Guest" |
| `NVPConfig` | The two settings |
| Shared client data | The board's heading, changed by an operator |
| Personal client data | Each user's sort order on the Settings page |
| Jobs | `tidy`, including failure |

The board's own sort order isn't stored for guests, since there is nobody to store it for.

## Server

```
com.sandy.aster.sample
├── SampleServer
├── dao/note/              Note, repo/NoteRepo
├── service/note/          NoteService, NoteSettings, TidyJob
└── endpoints/rest/
    ├── board/             NoteAPIs, vo/, vo/reqres/
    └── control/           ControlAPIs
```

```sql
CREATE TABLE note (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    text         VARCHAR(512) NOT NULL,
    author       VARCHAR(64) NOT NULL,
    done         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   DATETIME(3) NOT NULL,
    done_at      DATETIME(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
```

| Method | Path | Access |
|---|---|---|
| GET | `/Board/Note` | open |
| POST | `/Board/Note` | open |
| PUT | `/Board/Note/{id}/Done` | open |
| POST | `/Control/Tidy/FailNext` | `role:operator` |
| GET | `/ClientDataStore/Shared/**` | open |
| PUT, DELETE | `/ClientDataStore/Shared/**` | `role:operator` |
| any | `/ClientDataStore/Personal/**` | login |
| GET | `/NVPConfig/**`, `/Job/**` | login |
| PUT, POST, DELETE | `/NVPConfig/**`, `/Job/**` | `role:operator` |

These rules go in `app.json`, where `role:operator` is what applies when no rule matches. Until the gateway exists, a stand-in enforces them in development.
`/Control/Tidy/FailNext` also calls `requireRole( "operator" )`, to show how it is done in code.

## UI

```
sample-app-ui/projects/
├── app-board/src/features/notes/
└── app-control/src/features/settings/
```

Two SPAs, because the gateway must handle an application with more than one. Each shows the standard header, menubar, title and toolbar,
to be compared side by side with SConsoleNxtUI.

## Development setup

| Needs | Note |
|---|---|
| Java 25 and Node 24.15 or later | In Aster's own toolchain folder, used through `aster-env` |
| MySQL 8.4 | An existing server is fine. Aster only touches its own `aster_*` schemas, with a user limited to them |

- The server runs with the `dev` profile on port 9101. Database details come from the untracked file that `aster-create-dev-db-user` writes.
- `ng serve` proxies to `core/scripts/dev-gateway.mjs`, which stands in for the gateway. Its login page offers a guest, a user and an operator.

## Done when

1. Both SPAs work against the local server as guest, user and operator.
2. Restarting the server against its existing database applies no migrations twice and loses no data.
3. Changing a setting takes effect without a restart.
4. A failed `tidy` run shows in the history, and its status file says `failed`.
5. Stopping the server during a run marks that run as interrupted at the next start.
6. An `errorId` shown in the browser finds the matching line in the log.
7. The build fails if an API class uses a repository directly.
8. Memory use after an hour is recorded and compared with the 768 MB planning figure.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | MySQL in development; private Java and Node |
| 3   | 2026-12-24 | Approved |
| 4   | 2026-12-24 | Changes made while building |
