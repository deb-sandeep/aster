# Aster Architecture

What Aster is for, how it is put together, and where everything lives.

## Purpose and vision

A platform where many applications dock, share common services, and otherwise stay free.

Think of a harbour. Each application is a ship with a purpose and crew of its own. The harbour gives it a berth, and what every ship needs: a way in,
security, power and someone watching over it. It doesn't tell the ship what to carry.

```
   notes        backup        ...  the next one      applications: free inside
 ────┴────────────┴──────────────────┴────────       the contract: small and stable
  login · launchpad · routing · control · logs
  jobs · settings · deployment · backup              Aster: the same for all
```

Without a platform, every new application at home needs its own login, address, start script, backup and way to see whether it still works. Aster solves these
once. What we want to accomplish:

- **A new application is only about its own subject.** Everything around it is already there.
- **Everything is in one place** for the people who use it: one address, one login, one launchpad.
- **Everything is managed in one way** by whoever runs it: the same pages and scripts for every application.
- **Applications stay independent.** Each is developed, deployed, stopped and rolled back alone, and a fault in one doesn't affect the others.
- **The platform asks for little.** A constraint is added only if the platform can't do its work without it.

### What the platform provides

The common services and management that an application gets by docking.

| For | An application gets |
|---|---|
| Its users | A tile on the launchpad, the shared login, roles, and HTTPS |
| Its administrators | Start, stop and restart, health, logs, history of events, and a warning when a job fails |
| Its releases | Build, tests on both databases, deployment with a health check, and a way back |
| Its data | A schema and login of its own, and a nightly backup of the schema and configuration |
| Its developers | Optional libraries for errors, jobs, settings and logs, and for pages that look and behave alike |

### What an application must do

The few constraints, all part of one small contract.

1. **Describe itself** in a manifest, `app.json`: its ID, port, pages, roles and access rules.
2. **Listen only on its own port** on `127.0.0.1`, and say there whether it is healthy.
3. **Take the user from the gateway's headers**, instead of having a login of its own.
4. **Keep to its own schema and folders**, and use other applications only through their APIs.

Everything else is up to the application: its subject, data model, pages, jobs, and when it is released. Using server core and client core is the easy way to
meet the contract, not a part of it. The contract only ever grows by additions, so an application that works today goes on working.

Aster's scripts are narrower than the contract at present: they build and deploy a Java server with Angular pages.

### What it doesn't aim for

Limits that keep the platform small.

- Access from outside the home network.
- More than one server, load balancing or containers.
- Mixing pages of several applications on one screen. They link to each other instead.
- Business logic. That belongs in the applications.

## The big picture

One gateway in front, and each application on its own behind it.

```
 browser
    │  https://<server>/
    ▼
  Caddy                        HTTPS
    │  127.0.0.1:9000
    ▼
  gateway  ──────────────────  aster_gateway schema
    ├── /                      launchpad, login, own account
    ├── /admin/                these pages
    ├── /api/gateway/**        the gateway's own API
    ├── /apps/<id>/<spa>/      the pages of each application
    └── /api/<id>/**
          │  127.0.0.1:<port>
          ▼
        application  ────────  aster_<id> schema
```

Aster hosts home applications behind one address, one login and one launchpad. Each application is built, deployed and run on its own.

- **One process per application**, with its own port, memory, schema and logs. A fault in one doesn't stop the others.
- **Only Caddy can be reached from the network.** The gateway and the applications listen on `127.0.0.1`, so nobody can get around the gateway's checks
  from another device.
- **`launchd` runs the processes.** It starts them, and restarts one that crashes. If the gateway is down, the applications and their jobs go on.
- **The gateway holds no business logic.** It contains only what has to work the same for every application.

### Building blocks

What each part is, and what it is responsible for.

| Part | Responsible for |
|---|---|
| Caddy | HTTPS, with a certificate from its own local authority. Forwards everything to the gateway |
| Gateway | Login, access checks, routing, launchpad, admin pages |
| Application | Its own pages, API, data and jobs |
| Server core | What every server shares: errors, current user, jobs, settings, logs, database setup |
| Client core | What every page shares: the frame around it, common components, calls to the server |
| `launchd` | Starting, stopping and restarting the processes |
| MariaDB | One schema for each application, and one for the gateway |

The gateway is itself built on server core and client core.

### Technology

The main products and versions the platform is built on.

| Concern | Choice |
|---|---|
| Server | Java 25, Spring Boot 4.2, Spring MVC |
| Routing | Spring Cloud Gateway Server WebMVC, from Spring Cloud 2026.0 |
| Login | The gateway's own sessions. Spring Security supplies only bcrypt |
| Database | MariaDB on the server, MySQL 8.4 in development, with JPA and Flyway |
| Pages | Angular 22, Bootstrap, ng-bootstrap |
| Builds | Maven, npm |

## Inside the gateway

What happens to a request, and how the gateway knows its applications.

### The way of a request

Each request passes the same checks before an application sees it.

1. **Caddy** ends HTTPS and passes the request on.
2. **The gateway refuses** paths with `..`, `//`, `;` or encoded slashes, and changes asked for by another web site.
3. **It finds out who asks.** It removes any `X-Aster-*` headers that the browser sent, and sets its own: a request ID, and the user with their roles
   in this application.
4. **It checks access**, by the rules in the application's manifest. The first rule that matches counts.
5. **It answers or forwards.** Pages come straight from the release's files. API calls go to the application, without `/api/<id>` in front:
   `/api/sample-app/Board/Note` arrives as `/Board/Note`.

| Answer | Meaning |
|---|---|
| 401 | Nobody is logged in. For a page, the gateway leads to the login instead |
| 403 | The user doesn't have the role |
| 503 | The application is down |

The request ID is in the answer and in the logs, so one request can be followed through the gateway and the application.

### Registry

The deployed files are the list of applications; nobody registers one by hand.

The gateway looks at `$ASTER_HOME/apps/*/current` every 2 seconds. When a release changes, it reads the manifest again and adjusts routes and tiles, without
a restart. A manifest with a mistake is refused: the last valid one stays in force until the gateway restarts, and **Admin > Apps** shows the reason.

### Users and access

One login for everything, with roles for each application.

- **Gateway roles** are `USER` and `ADMIN`. An admin has every role of every application.
- **Application roles** come from the manifests, and admins grant them to users.
- **Sessions** are in the gateway's database and survive a restart. A change to a user or role applies to the next request.
- **Access** is `open`, `login` or `role:<name>`, for each SPA and each API rule. Hiding a tile protects nothing: the rules do.

### Health and control

How the gateway notices trouble, and who decides what runs.

- The gateway asks each application for its health every 5 seconds.
- **Jobs** report through small files in `$ASTER_HOME/status/<id>/`. The gateway reads them, and notices a failed or overdue job even if its application is
  stopped.
- **Only `launchd` knows what should run.** The gateway and `aster-ctl` both ask it, so they can't disagree. A stopped application stays stopped after a
  reboot.

## Inside an application

What an application consists of, and what it must agree on with the gateway.

### Manifest

The file `app.json` tells the gateway all it needs to know about an application.

| Field | Content |
|---|---|
| `contract` | The version of the agreement with the gateway |
| `id`, `name`, `version`, `section` | Who it is, and where its tiles go on the launchpad |
| `server` | Port, memory and health address. Not needed for an application of static pages only |
| `spas` | Its SPAs, each with a name, icon, colour and access |
| `tiles` | More tiles, each opening one page inside an SPA |
| `roles` | The roles that admins can grant |
| `api` | Access rules for its API |

The gateway refuses fields it doesn't know. So it is updated before the first application that uses a new one. The gateway itself has a shorter
`release.json` instead.

### Server layers

Code in a server depends in one direction only.

```
endpoints/rest     takes requests, checks and converts them
      ▼
   service         business logic, jobs, transactions
      ▼
     dao           entities and database access
```

Every build checks these rules. Server core sets itself up as soon as an application depends on it.

### User interface

Each application has one or more SPAs, all in the same frame.

```
<id>-ui/sp-apps/
└── app-<spa>/src/
    ├── main.ts                title, menu and routes
    └── features/<feature>/    pages, components, state, api
```

- An SPA is a separate set of pages with its own address and tile. Going from one to another loads a new page.
- A **feature** is an entry in the menu on the left. It can have several pages, each with its own title and toolbar.
- Client core supplies the header, the menu, dialogs and calls to the server, so that all applications look and behave alike.

## Data and files

Where data, configuration and logs are, and who owns them.

### Databases

Each application has a schema of its own, and a login that can use only that one.

- The schema is `aster_<id>`, with underscores for hyphens. Applications never read each other's: they call each other's API.
- **Flyway** brings the schema up to date when a server starts.
- Core keeps its own tables, `core_*`, in each schema: settings, saved choices of users, jobs and their history.
- **Going back to an earlier release doesn't undo changes to the schema.** So a change must also work with the release before it.

### Folders on the server

Everything of Aster is in one folder, `$ASTER_HOME`.

```
$ASTER_HOME/
├── apps/<id>/
│   ├── releases/<version>/    manifest, server and pages
│   └── current                link to the release in use
├── backups/                   nightly, and before a deployment that restarts
├── bin/                       scripts
├── config/<id>/               settings and passwords
├── data/<id>/                 files the application owns
├── logs/<id>/
└── status/<id>/               job status files
```

A release is never changed after it was copied. Deploying and going back only move the link `current`, and restart the server if needed.
Configuration is outside the releases, so neither touches it.

### Repository

One repository, but each part has its own version and is released alone.

| Folder | Content |
|---|---|
| `core/server-core`, `core/client-core` | The shared libraries |
| `core/aster-parent` | Fixed versions of Java libraries and build plugins |
| `core/contract` | The definition of `app.json` |
| `core/scripts` | The scripts described in this documentation |
| `gateway/` | The gateway's server and pages |
| `apps/<id>/` | One folder for each application |
| `docs/` | The platform's design |

Each application contains the core version it was built with. So a new core release doesn't force the others to be deployed again.

## Design decisions

Why the platform is built this way.

| Decision | Reason |
|---|---|
| One process per application | Each is deployed alone, and a fault stays in one place |
| Login in the gateway | Done once, for every application |
| Folder and manifest as the registry | No extra service. Works by copying files |
| `launchd` for processes | Already on the server, and independent of the gateway |
| Core as versioned libraries | Applications move to a new one when they are ready |
| Job status in files | A job never depends on the gateway |
| Everything under one address | One cookie and one certificate, and no exceptions for calls between sites |
