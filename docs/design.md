# Aster: platform design

Status: **draft for review** · Written 2026-12-24 · Covers iteration 1

Aster hosts a family of home applications behind one address, one login and one
launchpad. Each application is built, deployed and run on its own.

This repository is public. Hostnames, addresses, user names, passwords and
machine paths never appear in it; this document uses placeholders such as
`<server>` and `$ASTER_HOME`. See [Configuration and secrets](#10-configuration-and-secrets).

## Contents

1. [Goals and scope](#1-goals-and-scope)
2. [Architecture](#2-architecture)
3. [Repository layout](#3-repository-layout)
4. [The gateway-app contract](#4-the-gateway-app-contract)
5. [Gateway](#5-gateway)
6. [Server core](#6-server-core)
7. [Client core](#7-client-core)
8. [Application structure](#8-application-structure)
9. [Database](#9-database)
10. [Configuration and secrets](#10-configuration-and-secrets)
11. [Deployment](#11-deployment)
12. [Local development and testing](#12-local-development-and-testing)
13. [Sample application](#13-sample-application)
14. [Build order and acceptance](#14-build-order-and-acceptance)
15. [Risks and open items](#15-risks-and-open-items)
16. [Decision log](#16-decision-log)

---

## 1. Goals and scope

### Goals

- One launchpad and one login for every application.
- Applications are developed, deployed, rolled back and restarted independently.
- A failing application does not affect the others.
- A new application starts from a working skeleton, not a blank folder.
- SConsoleNxt and SConsoleNxtUI are the reference for code quality, package
  design and UI patterns.

### Iteration 1

| In | Later |
|---|---|
| Gateway: routing, registry, launchpad, login | Home-backup application (iteration 2) |
| User management | Migrating the existing home page and its status pages |
| Admin pages for applications | Push notifications. Mails about alerts came later |
| `server-core`, `client-core` | Start/stop controls for services outside Aster |
| Gateway database | Hosting existing applications |
| Sample application | API tokens for scripts |
| Build, deploy and rollback scripts | |

### Non-goals

- Access from outside the home network.
- More than one server, load balancing or containers.
- Micro-frontends. Applications link to each other by normal page loads.

## 2. Architecture

```
 browser
    │  https://<server>/
    ▼
  Caddy                       HTTPS, and plain HTTP for /ai/v1 only; forwards everything
    │  127.0.0.1:9000
    ▼
  gateway-server  ──────────  aster_gateway schema
    ├── /                     launchpad, login, admin      (gateway-ui)
    ├── /api/gateway/**       the gateway's own API
    ├── /apps/<id>/<spa>/     static files of each SPA
    └── /api/<id>/**
          │  127.0.0.1:<port>
          ▼
        <id>-server  ───────  aster_<id> schema
```

- **One process per application.** Each is a Spring Boot service with its own
  JVM, port, schema and log folder.
- **Only Caddy accepts network connections.** The gateway and all applications
  listen on `127.0.0.1`, so the gateway's access checks can't be bypassed from
  another device.
- **`launchd` runs the processes.** It starts them at login and restarts them after a
  crash. If the gateway is down, the applications and their jobs keep running.
- **The gateway is itself built on `server-core` and `client-core`.**

### Technology

| Concern | Choice |
|---|---|
| Java | 25 |
| Server | Spring Boot 4.2, Spring MVC |
| Routing | Spring Cloud Gateway Server WebMVC (Spring Cloud 2026.0) |
| Login | The gateway's own sessions in its database. Only bcrypt comes from Spring Security |
| Database | MariaDB on the server, MySQL in development, with JPA and Flyway |
| UI | Angular (current stable version at setup), Bootstrap, ng-bootstrap |
| Builds | Maven, npm |

Exact versions are fixed in `aster-parent`. The chosen gateway release passes WebSockets through. Code brought over
from SConsoleNxt needs porting from Spring Boot 3, including the move to Jackson 3.

### Memory

Each application gets 768 MB as a planning figure: `-Xmx256m -XX:+UseSerialGC` by
default, overridable in its manifest. The heap limit must always be set, because
Java otherwise allows a quarter of the machine's memory per process. Measured on
the development machine, an almost empty application with a database used 423 MB after
starting and 473 MB after 2,100 requests. To be measured again on the server.

## 3. Repository layout

```
aster/
├── pom.xml                     lists the servers, for IDEs only
├── core/                       libraries and tooling, never deployed alone
│   ├── docs/feature-enhancements/
│   ├── aster-parent/           Maven parent: Java, Spring and plugin versions
│   ├── contract/               schema of app.json
│   ├── server-core/
│   ├── server-rules/           structure rules for a server's tests
│   ├── client-core/
│   └── scripts/
│       ├── local/              run on the development machine
│       ├── server/             copied to the server by aster-deploy
│       └── hooks/              Git's
├── gateway/
│   ├── app.json
│   ├── docs/feature-enhancements/
│   ├── gateway-server/
│   └── gateway-ui/
├── apps/
│   └── <id>/
│       ├── app.json            manifest
│       ├── config.example/     template for the external config folder
│       ├── docs/feature-enhancements/
│       ├── <id>-server/
│       └── <id>-ui/
└── docs/
    ├── design.md
    └── feature-enhancements-guide.md
```

Core, the gateway and each application are separate scopes of work, so each keeps
its own feature records. The format is defined once, in the
[feature enhancements guide](feature-enhancements-guide.md). This document holds only
platform-wide design.

One Git repository, but no master build. Each server names `aster-parent` and
`server-core` by version, and each UI names `client-core` by version.

The root `pom.xml` only lists the servers, so that an IDE can open the repository as
one project. It is nobody's parent and releases don't use it. A new server is added to it.

### Core versions

Applications package the core version they were built with, so a new core release
doesn't force anyone to redeploy.

| Change | Who redeploys |
|---|---|
| New feature or fix in core | Applications that want it |
| Login, routing, launchpad or admin | The gateway only |
| Serious security fix in core or a framework | Every affected application |
| Breaking change to the contract | Every application, so it is avoided |

- Core follows semantic versioning. Minor versions only add.
- `server-core` is installed in the local Maven repository. `client-core` is packed
  as a versioned npm package in a local, untracked folder.
- Every release is tagged (`server-core-1.2.0`), so it can be rebuilt at any time.

## 4. The gateway-app contract

This is the only thing every application must agree on. It stays small, and
fields are only ever added. The gateway refuses fields it doesn't know, so it is
updated before the first application that uses a new one. An application that doesn't use `server-core` can still
be hosted if it meets the contract.

This section is the design. How to build an application to it, with code, is in **Admin > Docs**, in the Application-Aster Contract.

### Manifest: `app.json`

```json
{
  "contract": 1,
  "id": "sample-app",
  "name": "Sample",
  "version": "1.0.0",
  "section": "Examples",
  "server": {
    "port": 9101,
    "maxHeapMb": 256,
    "healthPath": "/actuator/health"
  },
  "spas": [
    { "id": "board", "name": "Board", "icon": "kanban", "color": "#c7f3fd", "access": "open" },
    { "id": "control", "name": "Control", "icon": "sliders", "color": "#ffddb9", "access": "login" }
  ],
  "roles": [ "viewer", "operator" ],
  "api": {
    "access": "login",
    "rules": [
      { "methods": [ "GET" ], "path": "/Board/**", "access": "open" },
      { "path": "/Control/**", "access": "role:operator" }
    ]
  }
}
```

- `id` is lowercase letters, digits and hyphens. `gateway` is reserved.
- `server` is optional, for applications that are only static pages.
- `access` is `open`, `login` or `role:<name>`. It is **required**; there is no
  silent default. For APIs the first matching rule wins, then `api.access` applies.
- Hiding an SPA doesn't protect its data. The API rules do.

An application can export features as launchpad tiles of their own (from server core 1.2.0):

```json
"tiles": [
  { "spa": "control", "path": "/jobs", "name": "Jobs", "icon": "clock-history", "color": "#fde9c7", "access": "role:operator" }
]
```

- Every SPA has a tile anyway, unless it says `"tile": false`. `tiles` adds more, each opening one page inside an SPA.
- `access` is optional and can only narrow the SPA's own access: the user needs both.

### Requests

The gateway strips `/api/<id>`, so `/api/sample-app/Board/Note` reaches the application as
`/Board/Note`. It refuses paths with `..`, `//`, `;` or encoded slashes, so that the access rules always judge the path the
application sees. It removes any `X-Aster-*` headers sent by the browser, then sets:

| Header | Content |
|---|---|
| `X-Aster-Request-Id` | Unique ID, also returned to the browser |
| `X-Aster-User-Id` | Permanent user ID, never reused; absent when nobody is logged in |
| `X-Aster-User` | Login name; absent when nobody is logged in |
| `X-Aster-Roles` | The user's roles **in this application** |

### Responses

APIs return SConsole's `AR` envelope: `{ data, executionResult: { status, message } }`.
Aster replaces its `exceptionTrace` with an `errorId`, which is the request ID and matches
the server log. Errors use real HTTP status codes. The gateway uses the same envelope for its own errors, such as "not logged
in" (401), "not allowed" (403) and "application is down" (503).

### Health and job status

- **Health:** the application answers `healthPath` with 200 when healthy. The gateway calls it
  directly and never exposes `/actuator/**` through its routes.
- **Jobs:** each job writes `$ASTER_HOME/status/<app-id>/<job>.json`, first to a temporary
  file and then by rename, so readers never see half a file.

```json
{ "job": "nightly-tidy", "overall": "ok|running|failed",
  "headline": "12 items tidied",
  "last_run": { "start": "...", "end": "..." },
  "next_scheduled": "...", "detail": {} }
```

Jobs report and the gateway reads. The reader decides that a job is overdue by comparing
`next_scheduled` with the clock, so a job in a stopped application is still noticed.

### Alerts

An application may report problems, one file per event, in `$ASTER_HOME/alerts/<app-id>/`. The gateway takes them in by name order and deletes them:

```json
{
  "event": "raise",
  "key": "board-full",
  "severity": "warning",
  "title": "The board is full",
  "detail": "Somebody couldn't add a note. Finish some, or raise the limit.",
  "link": "board/",
  "role": "operator",
  "at": "2026-12-26T05:30:00.120Z"
}
```

`"event": "resolve"` with the same `key` ends it. Only `event`, `key`, `at`, and for `raise` also `severity` and `title`, are required. The gateway raises
alerts for failed and overdue jobs, and for servers that are down, by itself.

### Mails

An application may send mails to the owner of Aster, one folder each, in `$ASTER_HOME/mail/<app-id>/`. The folder is written as `<name>.tmp` and renamed to
`<name>.mail`. It has a `mail.json` and the files that it names:

```json
{
  "id": "monthly-report/2027-01",
  "subject": "Report for January",
  "html": "<h1>Report</h1><img src='cid:chart.png'>",
  "inline": [ "chart.png" ],
  "attachments": [ "report.pdf" ],
  "link": "board/reports",
  "at": "2027-01-31T02:30:00.120Z"
}
```

Required are `id`, `subject`, `at`, and `text` or `html`. The gateway sends each ID once, and only to the recipient in its settings.

## 5. Gateway

It contains only what must work the same for every application. It never holds
business logic or combines data from several applications.

### 5.1 Registry and routing

- Watches `$ASTER_HOME/apps/*/current` and applies changes without a restart.
- Validates each manifest: contract version, unique ID, unique port, known
  access values. An invalid manifest is shown as an error on the admin page, and
  the last valid one stays in force until the gateway restarts.
- Serves `index.html` for unknown paths inside an SPA, so every page can be
  bookmarked and reloaded. This replaces SConsoleNxtUI's `?goto=` workaround.
- Sends `index.html` uncached and hashed files with long caching, so a new
  release shows up on the next page load.
- Passes through WebSockets, server-sent events and large uploads without buffering them.

### 5.2 Launchpad

- Tiles grouped in sections, in the style of `app-home`, built from the manifests.
- An application that exposes more than one tile gets a group of its own within its section, with its name as the heading and one health
  marker for the group. It stays a group for a user who may see only one of the tiles. An application with a single tile has no group.
- Applications propose tiles. An admin can hide and reorder them, and choose between two columns for their sections, but nobody registers them by hand.
- Tiles for external links, such as other services on the server, with an
  optional health address. Links of a section can form groups too.
- The admin pages have tiles of their own, for admins, in the section "Aster Platform". Mail is in "Aster Services", beside
  applications that serve others.
- Shows only what the current user may open. Open applications appear without login.
- Each tile shows application health. A failed or overdue job marks its application's tile red. One that an admin has stopped, or
  that is starting, has a grey marker.

### 5.3 Login and users

- A user has a login name, display name, password hash, state and gateway role.
- Gateway roles are `ADMIN` and `USER`. An `ADMIN` implicitly holds every application role.
- Application roles come from manifests, and admins grant them per user.

| Admins can | Users can |
|---|---|
| Create, disable and delete users | Change their password |
| Reset a password, forcing a change at next login | See and end their own sessions |
| Grant and remove application roles | |
| See and end anyone's sessions | |

- No self-registration. A setup script creates the first admin.
- The last active admin can't be deleted, disabled or demoted.
- Sessions live in the database and survive a gateway restart. Disabling a user or
  removing a role takes effect immediately.
- Repeated failed logins are slowed down per user and per address.
- Session cookies are `Secure`, `HttpOnly` and `SameSite=Lax`. Changes and WebSockets need an
  `Origin` header naming Aster's own address, so other web sites can't act for a user.
- Logins and changes to users are recorded in the history from step 4. Its page comes in step 5.
- There is no CORS filter. Everything comes from one address.

### 5.4 Application admin

All of this requires `ADMIN`.

| Action | Behaviour |
|---|---|
| Start, stop, restart | Through `launchd`. A stopped application stays stopped after a reboot |
| Status | State, version, uptime, memory, last exit reason |
| View logs | Live tail, level filter, search, download |
| Clean logs | Empties the current log and deletes old ones, after confirmation |
| History | Every action and state change, with user and time |

| State | Meaning |
|---|---|
| Stopped | An admin stopped it |
| Stopping | A stop or restart is under way |
| Starting | Process is up, not healthy yet, and within its start time limit |
| Running | Healthy |
| Unhealthy | Process is up, but its health check fails |
| Crashing | Several unexpected exits in a short time |
| Down | Should be running, but has no process |
| Invalid | Its manifest was rejected |

**Safety.** The browser sends an application ID and an action name, nothing else. The gateway
looks the ID up in its registry and runs one fixed `launchctl` command with separate
arguments, never through a shell. Log files are found from the ID, never from a
path in the request.

**The gateway itself** appears in the list and can be restarted but not
stopped, since nothing would be left to start it. `aster-ctl` does the same jobs from a terminal.

### 5.5 Gateway API

Under `/api/gateway`, following SConsoleNxt's naming:

| Path | Purpose |
|---|---|
| `/Session` | Login, logout, current user |
| `/Account` | Own password and sessions |
| `/Launchpad` | Sections and tiles for the current user |
| `/Alert` | Alerts for the current user, and what they have read or pinned |
| `/Admin/User`, `/Admin/User/{id}/Role`, `/Admin/User/{id}/Session` | User management |
| `/Admin/App`, `/Admin/App/{id}/{Start,Stop,Restart}` | Application control |
| `/Admin/App/{id}/Log` | View, follow, search, download and clean logs |
| `/Admin/Launchpad` | Order and hidden items |
| `/Admin/Link` | External link tiles |
| `/Admin/Audit` | History |
| `/Mail` | Takes a mail from another system at home, with a key |
| `/Admin/Mail` | Mails, their settings and keys |

## 6. Server core

A feature enters core only if it is **part of the contract** or **two
applications need it**. Core never imports application code. It configures
itself when added as a dependency. Every Aster server has a database, so core
expects a data source.

```
com.sandy.aster.core
├── api           AR, exception handling, request logging
├── security      current user, role checks
├── alert         reports problems to the gateway
├── mail          hands mails to the gateway
├── job           scheduling, history, status files
├── nvpconfig     settings, with entity and annotations
├── clientdata    ClientDataStore, with entity and API
├── db            data source defaults, Flyway setup
├── manifest      reads and checks app.json
├── log           log format, request ID
└── util          only what the above needs
```

| Feature | Origin | Notes |
|---|---|---|
| `AR` and exception handling | SConsoleNxt, changed | One shared handler replaces `try/catch` in every API method |
| Current user | New | Reads the contract headers |
| Jobs | New | Below |
| `NVPConfig` | SConsoleNxt | Brings its own entity instead of using the application's `dao` |
| `ClientDataStore` | SConsoleNxt, changed | Entries are **shared** or **personal** to a user |
| Logging | SConsoleNxt, changed | Rolling files with size and age limits |

### Jobs

A job is a class with a name, a schedule and a `run` method. Core provides:

- No overlapping runs of the same job.
- A history table with start, end, result and message.
- A manual "run now", from code or an API.
- The status file from the contract.
- Runs that were cut off by a restart are marked as failed at the next start.

### Left out on purpose

- **`EventBus`:** Spring's application events do this with typed classes instead of integer IDs.
- **`SConsoleClock`:** replaced by jobs and Spring scheduling.
- **Static `getBean()` and `getApp()`:** replaced by constructor injection.
- **Swing screens and ChemSpider client:** specific to SConsole.
- **External command runner:** starts in home-backup, and moves to core if a second
  application needs it.

## 7. Client core

`client-core` starts as SConsoleNxtUI's `lib-core`. Applications conform to the same
UI patterns.

**Kept:** `PageHeader`, `FeatureMenubar`, `PageTitle`, `PageToolbar`, `ToolbarAction`,
`AlertsDisplay`, `ModalDialog`, `ModalWait`, `EditableInput`, `CloseableBadge`,
`RemoteService`, `DownloadService`, the client data tree, Bootstrap overrides,
fonts and house code style. State stays in route-scoped services, without a state library. Its fields are signals, because current
Angular versions don't refresh the screen when plain fields change.

**Added:**

| Addition | Why |
|---|---|
| `AppShell` | SConsole applications each copy the header, menubar, wait dialog and icon highlighting into `main.ts`. In Aster an application supplies its title, menu and routes |
| Login handling | User name and logout in the header; sends the user to login when a session expires, then back to the page |
| Error display | Shows the `errorId` with the message |

**Changed:** assets such as fonts and icons are built into each SPA. The shared
`/core-assets/` path would tie all applications to one version of the look.

The launchpad, login and admin pages must work on phones. Other applications are designed for the desktop
first, with `AppShell` as the single place to improve that later.

Column headers that sort and filter came from the AI hub in 1.6.0. Widgets from SConsoleNxtUI's `perf-analysis` (card, slide-over, sparkline) move in
when an Aster application needs them.

## 8. Application structure

### Server

```
com.sandy.aster.<app>
├── <App>Server, <App>Config
├── dao/<domain>/                 entities, repo/
├── service/<domain>/             business logic, jobs, transactions
└── endpoints/rest/<feature>/
    ├── XxxAPIs                   thin: request in, AR out
    ├── helper/                   converts between VOs and service calls
    └── vo/, vo/reqres/
```

| Rule | SConsoleNxt today |
|---|---|
| Dependencies go `endpoints → service → dao` only | Three entities import VOs |
| Business logic is in `service`, so jobs and APIs share it | Mostly in `endpoints/.../helper` |
| APIs don't use repositories directly | Common |
| `@Transactional` only in `service`, and exceptions pass through it | Some API methods catch their own exceptions, which can commit a half-finished change |
| Constructor injection | Field injection and static lookups |

`server-rules` checks the layers, repository use, transaction placement and constructor
injection in every build.

### UI

```
<id>-ui/sp-apps/                  one folder per SPA
├── app-<spa>/src/
│   ├── main.ts, routes.ts
│   └── features/<feature>/       pages/ components/ state/ api/ entities/
├── <id>-common/                  only if SPAs share code
└── environments/
```

A feature is what an SPA's left menubar shows. It can have several pages, each with its own title and toolbar. A part of a page, such as the log viewer,
goes in the `components/` of its feature. An SPA without a menubar, such as `app-home`, has features too, reached by address.

| Folder of a feature | Holds |
|---|---|
| `content/` | Text that is built in, such as the documentation's |
| `pages/` | Components that a route shows, and styles they share |
| `components/` | Parts of pages, and pipes |
| `state/` | Stores, and logic without a UI |
| `api/` | Services that call the server, and their types |
| `entities/` | Types that belong to no single service |

A feature has only the folders it needs.

Each application has its own Angular workspace and can move to a new Angular version on its own schedule.

## 9. Database

- One schema per application, named `aster_<id>` with hyphens as underscores.
- One database user per schema, with access to nothing else.
- Applications never read each other's schemas. They call each other's APIs.
- Flyway applies migrations at startup. This replaces SConsoleNxt's hand-run `deploy-sql/` scripts.
- Core keeps its tables (`core_*`) and its own migration history in each schema, separate from the application's.
- Hibernate never changes the schema (`ddl-auto=none`).

### SQL that runs on both databases

Development uses MySQL 8.4 and the server runs MariaDB, so SQL stays within what both support:

| Avoid | Use |
|---|---|
| `JSON` columns and JSON functions | `LONGTEXT`, with the JSON checked in Java |
| Collations of one product, such as `utf8mb4_0900_ai_ci` | `utf8mb4_unicode_ci`, named in every `CREATE TABLE` |
| `RETURNING`, sequences, row aliases in upserts | `AUTO_INCREMENT`; upserts that repeat the parameter |
| Relying on default character sets, engines or SQL modes | Stating them |

Both use the same driver and Hibernate dialect, so they get the same SQL. They don't always behave the same: MariaDB cancels a
transaction ("Record has changed since last read") when it locks a row that another one has changed since it began. A `DELETE` or `UPDATE` that searches
without an index locks every row it looks at. So keep transactions short, find the rows first and change them by ID, and don't put housekeeping in the
same transaction as a result that matters.

Every deployment runs all tests on the server's MariaDB too, in schemas of their own.

**Rolling back an application doesn't roll back its schema.** Migrations must
therefore work with the previous release too: add first, and remove in a later release.

### Gateway schema: `aster_gateway`

`app.json` says what an application is. The database records what an admin decided about it. Whether it should run is
known only to `launchd`, so that the admin pages and `aster-ctl` can't disagree.
Each table arrives with the build step that needs it.

| Table | Main columns |
|---|---|
| `app_user` | `id`, `login_name` (unique), `display_name`, `password_hash`, `gateway_role`, `enabled`, `must_change_password`, `created_at`, `last_login_at` |
| `app_user_role` | `user_id`, `app_id`, `role` (unique together) |
| `launchpad_setting` | `id`, `item_key` (unique), `hidden`, `sort_order`, `column_no`, `last_seen_at` |
| `external_link` | `id`, `section`, `group_name`, `name`, `url`, `icon`, `color`, `health_url`, `access` |
| `audit_log` | `id`, `at`, `user_id`, `login_name`, `action`, `target`, `result`, `detail` |
| `alert` | `id`, `app_id`, `platform`, `alert_key`, `severity`, `title`, `detail`, `link`, `role`, `raised_at`, `last_at`, `occurrences`, `resolved_at`, `mailed_at` |
| `alert_user` | `alert_id`, `user_id` (unique together), `read_at`, `pinned` |
| `mail` | `id`, `sender_kind`, `sender`, `sender_mail_id` (unique together), `subject`, `recipient`, `state`, `attempts`, `next_attempt_at`, `last_error`, `resend_of`, `created_at`, `sent_at` |
| `mail_key` | `id`, `name` (unique), `key_hash` (unique), `created_at`, `last_used_at`, `revoked_at` |
| `mail_setting` | One row. The password is encrypted with a key outside the database |
| `app_session` | `id`, `token_hash` (unique), `user_id`, `device`, `address`, `created_at`, `last_used_at` |

### Core tables, in each schema that uses them

| Table | Main columns |
|---|---|
| `core_nvp_config` | `group_name`, `config_name`, `value`, `description` |
| `core_client_data` | `owner_id`, `cluster_name`, `data_key`, `data_value`, timestamps. An `owner_id` of `0` means shared |
| `core_job_run` | `job`, `trigger`, `started_at`, `ended_at`, `result`, `message` |

## 10. Configuration and secrets

As in SConsoleNxt, each server reads a configuration folder outside its jar. In Aster that folder
also sits outside the release folders, so deploying and rolling back never touch it.

| Kind | Where | Tracked |
|---|---|---|
| Defaults that are safe to publish | `src/main/resources/config/application.properties` | Yes |
| Template listing every setting to fill in | `config.example/` | Yes, with dummy values |
| Real values and secrets | `$ASTER_HOME/config/<id>/application.properties` | **Never** |
| Deploy target and paths | `core/scripts/local/deploy.local.conf` | **Never** |
| Development settings | `*.local.*` files | **Never** |

- The start command points Spring at the folder with `spring.config.additional-location`,
  so external values override the packaged defaults.
- Folders are readable only by the owner (`700`), and files are `600`.
- Secrets don't go in `launchd` files, command lines, logs or `app.json`.
- A server refuses to start if a required setting is missing, and names the setting.
- Deploy scripts never copy configuration from the repository. On first deployment they
  create the folder from the template and stop until it is filled in.

**Never tracked:** passwords, keys, tokens, certificates, hostnames, IP or MAC addresses,
user names, home folder paths, database dumps, logs, and screenshots showing any of these.
A Git pre-commit hook in `core/scripts` checks for the common cases.

## 11. Deployment

```
$ASTER_HOME/
├── apps/<id>/
│   ├── releases/<version>/       app.json, build.json, server/app.jar, ui/<spa>/
│   └── current -> releases/<version>
├── backups/<id>/                 the schema before each deployment, last five
├── backups/nightly/              every schema and the configuration, last 14 nights
├── bin/                          scripts for the server
├── config/<id>/                  external configuration
├── data/<id>/                    files the application owns
├── logs/<id>/
├── status/<id>/                  job status files
└── alerts/<id>/                  alerts not taken in yet
```

The gateway uses the same layout under the ID `gateway`, with `release.json` instead of `app.json`.

### Deploy

1. Build the server and UI, and run the tests.
2. Copy a new folder under `releases/`. A version is never overwritten.
3. Check the manifest and that the external configuration exists.
4. Switch `current` to the new release.
5. Restart the application, only if its jar or runtime settings changed.
6. Wait for a healthy response. If it doesn't come in time, switch back and restart.

The gateway notices the switch and refreshes routes and tiles. An application's API is
unavailable for a short time during a restart, and the gateway answers 503 meanwhile.

### Scripts

**Admin > Docs** describes each one in full. `aster-new-app` doesn't exist yet.

| Script | Purpose |
|---|---|
| `aster-env <command>` | Run a command with Aster's Java and Node |
| `aster-create-dev-db-user` | Create the development MySQL login, limited to `aster_*` schemas |
| `aster-dev-link <id>` | Let a local gateway find an application |
| `aster-datarefresh [id]` | Replace the local schemas with the server's |
| `aster-build <id>` | Test and build one application from the last commit |
| `aster-test-server-db <folder>` | Run a project's tests on the server's database |
| `aster-tunnel` | Open the server's gateway on the development machine |
| `aster-deploy <id>` | The steps above |
| `aster-rollback <id> [version]` | Switch to an earlier release |
| `aster-ctl <start\|stop\|restart\|status\|logs> <id>` | Control from a terminal |
| `aster-create-db <id>` | On the server: create an application's schema, login and configuration |
| `aster-backup` | On the server: save every schema and the configuration, each night |
| `aster-activate <id> <version>` | On the server: switch to a release, or back if it isn't healthy |
| `aster-new-app <id>` | Create an application from the template, including its feature records folder, and list its server in the root `pom.xml` |
| `aster-create-admin` | Create the first admin |

Old releases are removed after the last five.

### launchd

- One LaunchAgent per application, generated from its manifest by the deploy script.
- Stopping an application also disables its agent, so it stays stopped after a reboot.
- A server gets 20 seconds to finish running requests and jobs, and `launchd` kills it after 30. A job that can take
  longer must be able to start again after being cut off.
- LaunchAgents need a logged-in user, so the server must log in automatically
  after a reboot.

### HTTPS

Caddy serves `https://<server>/` with a certificate from its own local authority. It never sends
HSTS: browsers would then use HTTPS for every port of the server, and break its plain HTTP services.
Each device must trust that authority once. Plain HTTP on port 80 leads to the same address with
HTTPS. Two things are served there without it:

- The authority's certificate, at `/aster-ca.crt`, since a device needs it before HTTPS works.
- The AI hub's API for programs, at `/ai/v1/`. Old runtimes and small scripts shouldn't need the certificate. So keys, prompts
  and replies cross the home network unencrypted. A key opens nothing but the hub, within the limits of its application,
  and the hub can refuse it over plain HTTP. Caddy turns the address into `/api/ai-hub/v1/` at the gateway, on both ports.

The AI hub is also the only application that checks who is calling by itself. Its callers are programs, which have no
login. Its manifest opens `/v1/**`, and the hub wants a key there.

## 12. Local development and testing

- Each application runs without the gateway. A `dev` profile supplies a configurable fake user, and
  the packaged start command never enables it.
- Aster has its own Java and Node, outside the system's and Homebrew's folders. Every build runs through
  `core/scripts/local/aster-env`, so the versions other projects use never change.
- `ng serve` proxies to `core/scripts/local/dev-gateway.mjs`, a stand-in for the gateway that reads the application's
  `app.json`, enforces its access rules, and lets the developer choose who to be. It holds no address of another machine.
- Process control sits behind an interface: `launchd` on the server. In development the gateway only knows whether an
  application is healthy, and has no buttons for it.

| Level | Covers |
|---|---|
| Unit | Services, jobs, access rules, manifest validation |
| Contract | Headers stripped and set, 401/403/503 replies, WebSocket and upload pass-through |
| Security | Every admin API as anonymous, `USER` and `ADMIN` |
| Database | Migrations on an empty schema and on the previous release's schema |
| Architecture | The package rules in section 8 |
| UI | Production build, and browser checks of the affected pages |

## 13. Sample application

It proves each part of the contract, and `aster-new-app` generates from the same structure.

| Part | Proves |
|---|---|
| `board`: an open SPA | Access without login, deep links, shared client data |
| `control`: an SPA needing login, with an `operator` action | Login, application roles, personal client data |
| Own schema, migrations and settings | Database and `NVPConfig` setup |
| A scheduled job with a "fail next run" switch | Jobs, history, red tile |
| A live-updating page | WebSocket pass-through |
| "Crash" and "become unhealthy" buttons, for `operator` | Admin states and history |
| A check that calls another machine on the network | See the first risk below |

## 14. Build order and acceptance

| Step | Result |
|---|---|
| 1. Cores and a basic sample application | Runs on a development machine |
| 2. Gateway routing, registry and launchpad | Sample application opens from the launchpad |
| 3. Deploy scripts and first deployment | Runs on the server, reachable only from the server itself |
| 4. Login, user management and HTTPS | Open to the home network |
| 5. Admin pages, exported and grouped tiles, external links | Applications and the launchpad managed from the browser |
| 6. Rest of the sample application, and `aster-new-app` | Ready for home-backup |

Deployment comes third so that `launchd` and network surprises show up early. Until step 4
the gateway has no login, so Caddy doesn't forward to it; testing uses an SSH tunnel.

### Iteration 1 is done when

1. A new sample release goes live without restarting the gateway.
2. A release that fails its health check is rolled back automatically.
3. Killing the sample application's process shows in its history, and it recovers by itself.
4. A stopped application stays stopped after the server reboots, and the others come back.
5. A user without the `operator` role gets 403 from the API, not just a hidden button.
6. Forged `X-Aster-*` headers have no effect, and application ports can't be reached from another device.
7. A disabled user loses access on their next request.
8. A failed job turns its tile red.
9. `aster-new-app` produces an application that builds, deploys and appears on the launchpad.
10. The repository contains nothing from the "never tracked" list.

## 15. Risks and open items

| Item | Plan |
|---|---|
| macOS may block background programs from reaching other machines on the network. Home-backup depends on this | Tested in step 3: it was blocked until allowed once at the server's screen, and still works after a reboot. The sample's `reach` job checks it every hour |
| Aster schemas aren't backed up until home-backup takes them on | Include user accounts and external configuration in an interim backup before step 4 |
| The gateway is a single point of access | Applications and jobs keep running without it; `aster-ctl` works without it |
| Anything running as the same user on the server can call applications directly and claim to be any user | Accepted for a home server; revisit if untrusted software runs there |
| Development and server databases are different products | The SQL rules in section 9, and tests on the server's MariaDB before deploying migrations |
| Core grows into a dumping ground | The entry rule in section 6 |
| Some devices may be awkward about trusting the local certificate | Works on a Mac. iPhone and Android will be tried later; nothing waits for it |

## 16. Decision log

| Decision | Reason | Alternatives rejected |
|---|---|---|
| One process per application | Independent deployment, isolation of failures | Hot-loaded jars (class loader leaks, shared versions); one combined server (every change redeploys everything) |
| Spring gateway behind Caddy | Registry, login and admin need real code; Caddy already handles HTTPS well | Caddy alone |
| Servlet-based gateway | Same model as every application, so it can use `server-core` | Reactive gateway |
| `service` layer | Jobs and APIs share business logic | Logic in endpoint helpers |
| Core as versioned libraries | Applications upgrade when ready | Always using the latest core build |
| Login in the gateway, identity in headers | Done once, for every application | Login in each application |
| Folder and manifest as the registry | No extra service; works with a file copy | Service discovery server |
| `launchd` for processes | Already used on the server; survives gateway failure | Gateway starting child processes; Docker |
| UI state in signals | Current Angular refreshes on signals, not on plain field changes | Plain fields with `zone.js` |
| One Git repository | A core change and its first use fit in one commit | One repository per application |
| Complete mails in files, and lists in the database | Nightly backups stay small | Everything in the database |
| Status files for jobs | A job never depends on the gateway | Jobs calling the gateway |
| Tiles exported by the application's manifest | They always match what is deployed | A registration page in the gateway |
