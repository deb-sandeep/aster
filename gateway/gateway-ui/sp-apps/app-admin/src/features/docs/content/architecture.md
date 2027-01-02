# Aster Architecture

What Aster is for, how it is put together, and where everything lives.

## Purpose and vision

A platform where many applications dock, share common services, and otherwise stay free.

Think of a harbour. Each application is a ship with a purpose and crew of its own. The harbour gives it a berth, and what every ship needs: a way in,
security, power and someone watching over it. It doesn't tell the ship what to carry.

![Applications dock on the contract. Below it, Aster offers all of them the same services: login, launchpad, routing, control, logs, jobs, settings, database, deployment and backup. It also has two core libraries to build applications with](figures/fig-platform.svg)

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
| Its administrators | Start, stop and restart, health, logs, history of events, and alerts when something fails |
| Its releases | Build, tests on both databases, deployment with a health check, and a way back |
| Its data | A schema and login of its own, and a nightly backup of the schema and configuration |
| Its developers | [Core libraries](#core-libraries) for errors, jobs, settings and logs, and for pages that look and behave alike |

The gateway and the scripts provide most of this to any application that meets the contract. The rest comes with the
[core libraries](#core-libraries), so only applications that use server core have it: jobs, settings, and some features of logs and database. Their pages
say which.

#### Login

One account and one login for every application.

- **Log in once.** The login holds for all applications, and survives a restart of the gateway. It ends after 30 days without use, and after 180 days at
  the latest.
- **Two levels of roles.** A user of Aster is a normal user or an admin. Each application can add roles of its own, which admins grant to users.
- **The application doesn't handle passwords.** It gets the user's ID, name and roles with each request.
- **Accounts are managed in one place.** Admins create, disable and delete users, and reset passwords. A new or reset password is generated, and the user has
  to replace it before doing anything else.
- **Users look after themselves.** They change their password, see where they are logged in, and end those sessions.
- **Guessing is slowed down.** From the fifth wrong password on, the user name and the device have to wait, from 5 seconds up to 15 minutes.
- **A history of who did what.** Logins, changes to users and roles, and starts and stops are kept for a year.

How roles become access is in [Users and access](#users-and-access).

#### Launchpad

The home page, with a tile for everything that a user may open.

- **Tiles appear by themselves.** They come from the application's manifest: one for each SPA, and more for single pages inside one.
- **Each user sees only what they may open.** Guests see the open tiles.
- **Trouble shows on the tile:** down, starting, stopped, or a job that failed or is overdue.
- **Tiles are in sections.** An application names its section. If it has several tiles, they form a group.
- **Admins arrange it.** They set the order and the column of each section, and hide tiles, groups or whole sections. Hiding is only tidiness: access rules do the protecting.
- **Links to other things** can have tiles too, such as a router's page, a shared folder or a remote screen. The gateway can check each minute whether a web
  address is up. Links that belong together can form a group.
- **Aster's own admin pages** have tiles too, which only admins see. Mail is in the section "Aster Services", beside applications that serve
  others, such as the AI hub. The rest are in "Aster Platform".

#### Routing

One address for everything, and the path to the right application.

- **One address and one certificate.** Pages are at `/apps/<id>/<spa>/` and APIs at `/api/<id>/`. No application needs an address or HTTPS of its own.
- **Routes come from the manifest.** A new release or application is found within seconds, without a restart of the gateway.
- **Access is checked before the application is asked**, for each SPA and by rules for the API.
- **Pages are served by the gateway**, straight from the release. They can be opened even while the application's server is down.
- **Browsers always get the current pages.** Files whose name changes with each build are kept by the browser for a year. It asks about all others each time.
- **WebSockets and long answers work.** The gateway sets no limit on how long an answer takes.

The checks are in [The way of a request](#the-way-of-a-request).

#### Control

See what runs, and start, stop or restart it.

- **The state of every application** on one page, with its version, running time, memory and last exit.
- **Start, stop and restart** from the admin pages, or with `aster-ctl`. A stopped application stays stopped, also after a reboot.
- **A crashed application is started again** by `launchd`. The crash is in the history.
- **Health is more than running.** An application that runs but doesn't answer properly is shown as unhealthy.
- **Stopping is gentle.** Requests and jobs in progress get some seconds to finish.

| State | Meaning |
|---|---|
| Running | It runs and says it is healthy |
| Starting, stopping | On its way. It may take 60 seconds to become healthy |
| Unhealthy | It runs, but three health checks in a row failed |
| Crashing | It ended unexpectedly three times within 10 minutes |
| Down | It should run, but doesn't |
| Stopped | Somebody stopped it |
| Invalid | It never had a manifest that the gateway accepts |

The gateway itself can only be restarted there, since nothing on the page could start it again.

#### Logs

Every application's log, in the browser and in one format.

- **Read them on the admin pages:** follow new entries as they are written, show only warnings or errors, search all files, and download or clean them.
- **Tracing a request.** The gateway gives each request an ID, and passes it to the application. With it in both logs, one request can be followed through both.
- **What was printed before logging began** is kept in `launchd.log`, such as the reason why a server didn't start.

**With server core**, an application needs no setup for this:

- Each line has the time, level, request ID and origin. Each run of a job has an ID of its own too.
- A new file begins each day and after 10 MB. Files are kept for 14 days, up to 200 MB for each application.

#### Jobs

Work on a schedule, with a history and a warning when it fails. Comes with server core.

- **The developer writes only the work.** The schedule, the description and the job's data are in the configuration, so they change without a new build. The
  same job can be set up several times with different data.
- **Runs on a schedule, or when asked.** A job never overlaps itself.
- **A job remembers.** It can save where it got to, such as the last date imported. A failed run doesn't lose or spoil that.
- **Every run is recorded** with its result, remarks, and the error if it failed. The history is kept for 90 days, and has an API for the application's pages.
- **Trouble is noticed.** A job that failed, or is more than 5 minutes late, shows on the launchpad and the admin pages, even if the application is stopped.
- **Restarts are safe.** A running job gets 18 seconds to finish. If it can't, the run is recorded as failed.

An application without server core can report its jobs too, by writing the same status files.

#### Alerts

One place for everything that needs attention, and mails about it.

- **A bell in the header of every page** shows how many alerts are unread, in red if something is broken now. It leads to the page with all of them.
- **Failed and overdue jobs, and servers that are down for 2 minutes**, are noticed by the gateway. Applications can report anything else.
- **A problem is one alert** from its beginning to its end. Repeats are counted.
- **Each user** marks alerts as read or pins them. Admins see all, others only those for their role.
- **Mails:** errors at once, warnings in a summary at 08:00. They have only titles and a link.
- Alerts are deleted after 90 days, unless they are pinned.

Whether alerts are mailed, and to whom, is in the settings of [Mail](#mail). The time of the summary is `aster.gateway.mail.summary-cron` in the gateway's external
configuration.

If the server itself or the internet is down, no mail can be sent.

#### Mail

Sends mails of applications and of other systems at home to one recipient, and keeps them.

- **Every mail goes to the one recipient in the settings.** No sender can choose another.
- **Applications** need no address, password or key. **Other systems** at home call `POST /api/gateway/Mail`, each with a key of its own, made in Admin > Mail > Keys. That
  page also shows how.
- **HTML, images and attachments**, up to 15 MB in a mail, and 30 mails an hour from each sender.
- **A mail is saved first.** If the mail server can't be reached, the gateway tries again for 3 days. If mails don't get out, an alert appears, which isn't mailed.
- **Admin > Mail** lists all mails. They can be read, sent again, downloaded and deleted. After 365 days they are deleted, unless the settings say otherwise.
- **The settings are in the database**, with the password encrypted. Its key is `config/gateway/mail.key`. If that file is lost, enter the password again.
- **The complete mails** are files in `data/gateway/mail/`, which isn't in any backup. The list of them is.
- **In development nothing is sent**, unless the gateway is started with `--aster.gateway.mail.delivery=true`.

Many mail accounts need an app password, not the normal one.

#### Settings

Values that can change while an application runs. Comes with server core.

| Kind | Where | For |
|---|---|---|
| Configuration | `config/<id>/application.properties` | Passwords, addresses, schedules. Read when the server starts |
| Settings | The application's database | Values to change while it runs, such as a limit or a list |
| Saved choices | The application's database | What pages remember, for one user or for all |

- **A setting is one marked field in the code.** Its first value is the default, and it is saved the first time the application starts.
- **A change applies at once**, without a restart, and the application can react to it. A value that doesn't fit the field is refused.
- **An API comes with it**, on which an application can build its settings page.
- **Saved choices** hold any small piece of data, up to 256 KB each, such as a filter or the layout of a page.

#### Database

A schema for each application, kept apart from all others.

- **Its own schema and login.** `aster-create-db` makes both, with a generated password. The login can use only that schema.
- **Tested on both databases.** `aster-build --server-db`, and so each deployment, runs the tests on the development database and on the server's.
- **Real data for development.** `aster-datarefresh` copies the server's databases to the development machine.

**With server core**, the schema also looks after itself:

- **It is brought up to date** when the server starts, by numbered scripts that come with the release.
- **A wrong address does no harm.** A server refuses to start on a schema whose name doesn't begin with `aster_`.

What is where is in [Databases](#databases).

#### Deployment

From the last commit to the running application, with one command.

- **One command.** `aster-deploy <id>` builds, tests, copies and switches. `aster-rollback <id>` goes back.
- **Only what was committed and tested** gets to the server, and each version only once.
- **A bad release undoes itself.** If the application isn't healthy within 60 seconds, the server returns to the release before.
- **As little interruption as possible.** If only pages changed, nothing restarts. If the server changed, the application is away for some seconds, and
  the others aren't affected.
- **Data is saved first.** Before a restart, the schema is saved on the server.
- **Earlier releases stay on the server.** The last 5 are kept.

Going back doesn't undo changes to the database.

#### Backup

A copy of every schema and the configuration, each night.

- **Automatic.** A new application is included from the night after its configuration was created. There is nothing to set up.
- **At 01:30, all schemas and the configuration.** The last 14 backups are kept.
- **Before each deployment that restarts**, that application's schema. The last 5 are kept.
- **A copy elsewhere.** Each deployment fetches the server's latest nightly backup to the development machine, which keeps 5.

**Not covered yet:** files in `data/<id>/` aren't in any backup, and without deployments no new copies leave the server.

#### AI

One place through which every program at home uses AI models, whether it runs on Aster or not.

- **Two addresses, one API.** `http://<server>/ai/v1/` needs nothing but a key, so that the simplest script can use it. `https://<server>/ai/v1/` is for
  programs with sensitive data, which must trust Aster's certificate.
- **A key for each program.** An admin adds it as an application on the hub's pages, with the models it may use and its budget. The key is shown once, and can be
  revoked. It opens nothing but the hub.
- **Local first.** The hub sends a request to the models of the application's choice, and goes on to others when one fails or is held back. Paid models need a
  budget, and are never used only because others are busy.
- **Everything is recorded:** each request and reply, as it was sent, with tokens, cost and the reason for choosing the model. If that can't be stored, nothing is
  sent. Nothing is deleted by itself: the hub's Storage page shows how long there is space, and prunes.
- **Speech to text.** Whisper runs on the server as a service of its own, `local.whisper`, and only the hub calls it. For live dictation, a page connects to the hub
  with a ticket that its application got with its key. Caddy drops `Origin` and `Cookie` from calls to `/ai/v1/`, so that pages from other addresses can connect.
- **Live view.** A page shows what is running and waiting at this moment, and lets an operator step in.

The audit files are in `data/ai-hub/traffic/`, and **not in any backup**. The key that encrypts the providers' keys is `config/ai-hub/gateway.key`.
How a program calls the hub is in [Using AI models](contract.md#using-ai-models).

### Core libraries

Ready-made services that applications build on, instead of each writing its own.

There is one library for each side of an application. The gateway is built on them too.

| Library | For | Gives an application |
|---|---|---|
| Server core | Java servers | Errors, current user, settings, saved choices, jobs, logs, database setup |
| Client core | Angular pages | The frame around every page, components, server calls, login handling, a jobs page |

- **Optional.** The contract doesn't ask for them, but they meet most of it without any code.
- **Each application chooses its version**, and contains the one it was built with. A new release of a library changes nothing until the application takes it.
- **Only what is shared gets in:** what the contract needs, or what two applications need.
- **Made to work together.** What server core reports, client core can show: errors, jobs and saved choices.

The sample application in `apps/sample-app` uses both, and is the pattern for new ones.

#### Server core

What a Java server gets by adding one dependency, `server-core`.

It sets itself up when the server starts. The application needs only its ID, port and database in its configuration.

| Service | What the application can leave to it | Used through |
|---|---|---|
| Answers and errors | One form for every answer. An exception becomes the right status, with a message for the user and an ID that finds it in the log. Details of unexpected errors stay in the log | `AR`, `NotFoundException`, `ConflictException` and others |
| Current user | Who is asking, and with which roles | `CurrentUser` |
| Settings | Values in the database that change while the server runs | `@NVPConfig`, `NVPManager` |
| Saved choices | Any small piece of data that pages want to keep, for one user or for all | `ClientDataStore`, and its API |
| Jobs | Schedule, history, memory between runs, status for the gateway | `AsterJob`, `JobManager` |
| Alerts | Reporting a problem to the gateway, and that it is over | `Alerts` |
| Logs | Files, format, clean-up, and an ID for each request and run | Nothing to do |
| Database | Core's own tables, then the application's numbered scripts | Scripts in `db/migration` |
| Safe defaults | Listens only on `127.0.0.1`, answers health checks, and lets requests finish before it stops | Nothing to do |

**A setting** is a field with its default value:

```java
@NVPConfig( description = "Days to keep a finished note" )
private int keepDoneDays = 30 ;
```

**A job** is a class with one method. What it returns goes into the history, and an exception marks the run as failed:

```java
@Component
@RequiredArgsConstructor
public class TidyJob extends AsterJob {

    private final NoteService noteService ;

    @Override
    public String executeJob( JobContext ctx, JobState state ) {
        return noteService.deleteOldNotes() + " notes deleted" ;
    }
}
```

**An error** is only thrown. The user sees the message:

```java
throw new NotFoundException( "Note " + id + " not found" ) ;
```

A small companion, `server-rules`, checks in each build that the server keeps to the [server layers](#server-layers).

#### Client core

What Angular pages get from the package `@aster/client-core`.

| Service | What the application can leave to it | Used through |
|---|---|---|
| Frame | Header with the bell for alerts, menu on the left, user name and logout, page titles, common look and fonts | `bootstrapAsterApp` |
| Login handling | Who is logged in. When a session ends, it leads to the login and back to the same page, and warns first if a page reports unsaved work | `SessionService` |
| Server calls | Addresses, unpacking answers, a wait dialog, and errors as messages fit for the user | `RemoteService`, `DownloadService` |
| Page parts | Title, toolbar, messages, dialogs, text that can be edited in place | `page-title`, `page-toolbar`, `alerts-display`, `modal-dialog`, `editable-input` |
| Tables | Headers that sort and filter, also for lists that the server searches | `TableView`, `ColumnHeaderComponent`, `SearchHead` |
| Saved choices | Reading and writing what server core keeps, also as a tree of settings | `ClientDataStoreService`, `ClientDataTree` |
| Jobs page | A complete page with jobs, history, and a button to run one | `jobsRoute` |

**An SPA** is a title, a menu and its pages. This one gets the jobs page with a single line:

```typescript
bootstrapAsterApp( {
  appId: 'sample-app',
  title: 'Sample > Control',
  menu: [
    { routePath: '/settings', iconName: 'sliders', label: 'Settings' },
    { routePath: '/jobs', iconName: 'clock-history', label: 'Jobs' },
  ],
  routes: [
    { path: 'settings', title: 'Settings', component: SettingsPageComponent },
    jobsRoute( 'jobs', 'operator' ),
  ],
} )
```

**A call to the server** needs only the path within the application:

```typescript
@Injectable( { providedIn: 'root' } )
export class NoteApiService extends RemoteService {

  getNotes():Promise<Note[]> {
    return this.getPromise( '/Board/Note' ) ;
  }
}
```

### What an application must do

The few constraints, all part of one small contract.

1. **Describe itself** in a manifest, `app.json`: its ID, port, pages, roles and access rules.
2. **Listen only on its own port** on `127.0.0.1`, and say there whether it is healthy.
3. **Take the user from the gateway's headers**, instead of having a login of its own. Only the [AI hub](#ai) also takes keys, from programs.
4. **Keep to its own schema and folders**, and use other applications only through their APIs.

Everything else is up to the application: its subject, data model, pages, jobs, and when it is released. Using server core and client core is the easy way to
meet the contract, not a part of it. The contract only ever grows by additions, so an application that works today goes on working.

Aster's scripts are narrower than the contract at present: they build and deploy a Java server with Angular pages.

How to do all this, with code, is in the [Application-Aster Contract](contract.md#application-aster-contract).

### What it doesn't aim for

Limits that keep the platform small.

- Access from outside the home network.
- More than one server, load balancing or containers.
- Mixing pages of several applications on one screen. They link to each other instead.
- Business logic. That belongs in the applications.

## The big picture

One gateway in front, and each application on its own behind it.

![The browser reaches only Caddy. Caddy passes requests to the gateway, and the gateway to the applications. The gateway and each application have a schema of their own](figures/fig-big-picture.svg)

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
| Caddy | HTTPS, with a certificate from its own local authority. Forwards everything to the gateway. Plain HTTP leads there. It also serves the certificate that devices have to trust, at `/aster-ca.crt`, and the [AI hub's](#ai) API for programs, at `/ai/v1/` |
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

![The checks in the gateway: a plain path, the origin of a change, who asks, and the access rules. A request that fails one is refused](figures/fig-request.svg)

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
- **Alerts** come the same way: applications leave files in `$ASTER_HOME/alerts/<id>/`, and the gateway takes them in every 5 seconds.
- **Mails** too, in `$ASTER_HOME/mail/<id>/`.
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

![A server's layers: endpoints/rest uses service, service uses dao, and dao uses the schema. All of them can use server core](figures/fig-server-layers.svg)

Every build checks these rules. Server core sets itself up as soon as an application depends on it.

### User interface

Each application has one or more SPAs, all in the same frame.

```tree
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

```tree
$ASTER_HOME/
├── alerts/<id>/               alerts that the gateway hasn't taken in yet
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
| Job status and alerts in files | A job never depends on the gateway, and no alert gets lost while it is down |
| Everything under one address | One cookie and one certificate, and no exceptions for calls between sites |
