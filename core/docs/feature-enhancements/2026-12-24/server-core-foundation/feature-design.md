# Server core foundation

> Format: see [Feature enhancements README](../../README.md)

**Status:** approved

The first release of `aster-parent` and `server-core`: what every Aster server
shares. Implements section 6 of the [platform design](../../../../../docs/design.md).

## Scope

| In | Not yet |
|---|---|
| `aster-parent` | Gateway, deploy scripts |
| `AR`, error handling, request ID, logging | Running external commands |
| Current user | Live updates to the browser |
| Database and migration setup | Catching up on missed job runs |
| `NVPConfig`, `ClientDataStore`, jobs | |
| JSON Schema for `app.json` | |

## Changes made to the platform design

1. **New header `X-Aster-User-Id`.** Personal data needs an owner that never changes and is
   never reused. A login name could be deleted and created again for someone else.
2. **`core_client_data.owner` becomes `owner_id`,** with `0` for shared entries. A unique key
   treats empty owners as different from each other, so an empty owner would allow duplicates.
3. **`errorId` is the request ID.** One ID then finds everything about a request.

## aster-parent

- Inherits from `spring-boot-starter-parent` and imports the Spring Cloud versions.
- Sets Java 25, UTF-8 and the versions of libraries Spring Boot doesn't manage.
- Configures Lombok, the executable jar, and unit and integration test runs.
- Holds no dependencies itself. An application declares what it uses.

| Library | Starting version |
|---|---|
| Spring Boot | 4.2.1 |
| Spring Cloud | 2026.0.1 |
| ArchUnit | 1.5.1 |

The database driver, Flyway and Lombok use the versions Spring Boot manages, where it does.

The build stops with a clear message unless it runs on Java 25, which `aster-env` provides.

## How an application uses core

```xml
<parent>
    <groupId>com.sandy.aster</groupId>
    <artifactId>aster-parent</artifactId>
    <version>1.0.0</version>
    <relativePath/>
</parent>
```

It adds `server-core`, or `server-core-db` if it has a database, as a dependency and sets `aster.app-id`. Core configures itself through Spring
Boot auto-configuration, so there is nothing to scan or import.

- Core registers its own package for entities and repositories. An application must not use
  `@EntityScan` or `@EnableJpaRepositories`, since they would hide core's.
- The database features (`nvpconfig`, `clientdata`, job history) are in a second library, `server-core-db`, which
  brings in `server-core`. An application without a database uses `server-core` alone and loads none of that code.
- Classes meant for applications are in the feature package. Everything else is in an `internal`
  package below it, and an ArchUnit rule stops applications from using those.

| Property | Default | Purpose |
|---|---|---|
| `aster.app-id` | required | The ID in `app.json` |
| `aster.home` | `$ASTER_HOME` | Root for logs, data and status files |
| `aster.nvpconfig.enabled` | `true` | |
| `aster.clientdata.enabled` | `true` | |
| `aster.job.enabled` | `true` | |
| `server.address` | `127.0.0.1` | Set by core; an application shouldn't change it |

## API responses and errors

`AR` keeps SConsoleNxt's shape, with `errorId` in place of `exceptionTrace`:

```json
{ "data": null,
  "executionResult": { "status": "ERROR", "message": "Note 12 not found", "errorId": "7f3a9c21" } }
```

An API method returns `AR.success( data )` and contains no `try/catch`. Services throw, and
one handler in core translates:

| Thrown | Status | Message shown | Logged as |
|---|---|---|---|
| `InvalidRequestException`, or Spring's own binding and validation errors | 400 | The exception's | Info |
| `NotLoggedInException` | 401 | Fixed text | Info |
| `NotAllowedException` | 403 | Fixed text | Warning |
| `NotFoundException` | 404 | The exception's | Info |
| `ConflictException` | 409 | The exception's | Info |
| Anything else | 500 | "System error" with the `errorId` | Error, with stack trace |

- An exception can carry data, such as a list of validation errors. It is returned in `data`, as
  SConsoleNxt's `badRequest( message, data )` does.
- **`IllegalArgumentException` is no longer a 400.** Libraries throw it too, so a bug could look like the
  user's mistake.
- SConsoleNxt's `functionalError`, which returns status 200 with an error inside, is dropped.

## Request ID and logging

- Core takes `X-Aster-Request-Id` from the request, or creates one, and returns it in the response.
- It is on every log line written while handling the request. Job runs get an ID the same way.
- One log file per application, `$ASTER_HOME/logs/<app-id>/app.log`. It rolls at 10 MB, and keeps at most 14 days and 200 MB.
- Development also logs to the console.
- Line format, which the admin log viewer will rely on: `2026-01-31 14:05:09.123 INFO  [7f3a9c21] NoteService - message`

SConsoleNxt's per-thread log files and `LogIndenter` aren't brought over. The request ID does their job of
keeping related lines together.

## Current user

```java
public record AsterUser( long id, String loginName, Set<String> roles ) {}
```

`CurrentUser` can be injected anywhere. It offers `get()`, `isLoggedIn()`, `hasRole( role )`,
`requireLogin()` and `requireRole( role )`.

- The gateway enforces the rules in `app.json`. These methods are for checks that depend on data, such as "only the
  author can delete a note".
- For a gateway admin, the gateway sends every role the application declares, so applications need no special case.
- There is no user inside a job.
- In the `dev` profile, `aster.dev.user.*` supplies a user when the headers are missing. A server started from a
  release folder refuses to run with that profile.

## Database

- One driver and one Hibernate dialect for both MySQL and MariaDB. The first task is to confirm the
  MariaDB driver works with both; otherwise the MySQL driver is used for both.
- A small connection pool: at most 5 by default.
- `ddl-auto=none`, and `open-in-view=false`. SConsoleNxt keeps the database session open while the response is
  written. In Aster a helper converts entities to VOs inside the service's transaction, so late
  queries can't hide in JSON conversion.

**Migrations** run at startup in two passes with separate histories:

| Pass | Scripts | History table |
|---|---|---|
| Core | `db/aster-core`, inside `server-core-db` | `core_schema_history` |
| Application | `db/migration`, inside the application | `flyway_schema_history` |

Both accept a schema that already has tables, which hosting an existing application will need. Core refuses
any schema whose name doesn't start with `aster_`, so a wrong address can't create tables in another project's data.

```sql
CREATE TABLE core_nvp_config (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    group_name   VARCHAR(128) NOT NULL,
    config_name  VARCHAR(128) NOT NULL,
    value        TEXT NOT NULL,
    description  VARCHAR(512),
    UNIQUE KEY uk_nvp ( group_name, config_name )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE core_client_data (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    owner_id     BIGINT NOT NULL DEFAULT 0,
    cluster_name VARCHAR(256) NOT NULL,
    data_key     VARCHAR(128) NOT NULL,
    data_value   LONGTEXT NOT NULL,
    created_at   DATETIME(3) NOT NULL,
    updated_at   DATETIME(3) NOT NULL,
    UNIQUE KEY uk_client_data ( owner_id, cluster_name, data_key )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE core_job_run (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    job            VARCHAR(64) NOT NULL,
    trigger_type   ENUM( 'SCHEDULE', 'MANUAL' ) NOT NULL,
    triggered_by   VARCHAR(64),
    started_at     DATETIME(3) NOT NULL,
    ended_at       DATETIME(3),
    result         ENUM( 'RUNNING', 'OK', 'FAILED' ) NOT NULL,
    message        VARCHAR(1024),
    request_id     VARCHAR(32) NOT NULL,
    KEY ix_job_run ( job, started_at )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
```

Times are stored in UTC. The collation is named because client data names rely on case-insensitive
comparison, and the two databases have different defaults. These tables follow the shared SQL rules in
section 9 of the platform design.

## NVPConfig

Applications use it as in SConsoleNxt: `@NVPConfigGroup` on a class, `@NVPConfig` on fields, an optional
change listener method, and `NVPManager` for direct access. Values are created with the field's
default on first use.

The inside changes:

| SConsoleNxt | Aster | Why |
|---|---|---|
| Entity callback finds the manager through `SConsole.getBean()` | The manager applies changes itself | No application class in core |
| Listeners told before the transaction commits | Told after it commits | A rolled-back change must not reach the fields |
| Shared `SimpleDateFormat` and plain `HashMap`s | `java.time` and concurrent collections | Not safe with several threads |
| Application calls `processNVPConfigAnnotations()` | Fields are filled before the application starts serving | Nothing to forget |

A value that a field can't hold is refused with a 400, and `true`/`false` must be spelled correctly. A listener that saves data
needs its own new transaction, since the one that changed the setting has ended.

Dates are stored in ISO format. There is no old data to convert.

`GET /NVPConfig`, `GET /NVPConfig/{group}` and `PUT /NVPConfig/{group}/{name}` let an application offer a settings page.
Changing a value requires login. An application narrows this to a role in `app.json`.

## ClientDataStore

As in SConsoleNxt, including clusters, super clusters and the 'name has no slash' rule, with a scope added
to each path:

```
/ClientDataStore/{Shared|Personal}/{cluster}
/ClientDataStore/{Shared|Personal}/{cluster}/{key}
/ClientDataStore/{Shared|Personal}/SuperCluster/{superCluster}
```

- `Personal` uses the current user's ID and answers 401 without one. An ID is never accepted from the client.
- `Shared` follows the application's own rules in `app.json`.
- Values are limited to 256 KB.

## Jobs

```java
@Component
public class TidyJob extends Job {

    public TidyJob() { super( "tidy", "0 0 2 * * *" ) ; }

    @Override
    protected JobResult run( JobContext ctx ) {
        int count = noteService.tidy() ;
        return JobResult.ok( count + " notes tidied" ) ;
    }
}
```

- The schedule is a cron expression in the server's time zone. `aster.job.<name>.schedule` overrides it, and `-` turns the
  schedule off.
- A job fails by returning `JobResult.failed( message )` or by throwing.
- `ctx.detail( key, value )` adds to the `detail` part of the status file.
- A second run of a job that is already running is refused: 409 when manual, logged and skipped when scheduled.
- Jobs run on their own small thread pool, so they don't take request threads.
- Core doesn't wrap a run in a transaction. A long job would hold one open for its whole length.

**Lifecycle**

| Event | History row | Status file |
|---|---|---|
| Server starts | Rows left `RUNNING` become `FAILED`, "Interrupted by a restart" | Written for every job |
| Run starts | New `RUNNING` row | `running` |
| Run ends | Result and message | `ok` or `failed`, with the next scheduled time |

History is kept for 90 days.

**Missed runs.** If the server is down at the scheduled time, the run is skipped and the next one happens as scheduled. The status file
stays overdue until the server starts. Home-backup may need to catch up, which would be added then.

| Endpoint | Purpose |
|---|---|
| `GET /Job` | Every job: schedule, last run, next run |
| `GET /Job/{name}/Run` | Recent runs |
| `POST /Job/{name}/Run` | Run now. Requires login; an application narrows it to a role in `app.json` |

## Manifest schema

`core/contract/app.schema.json` is the exact definition of `app.json`. The gateway, the deploy script and each application's
build check against the same file.

## Tests

- Unit: exception translation, NVP conversion, job overlap, status file contents.
- Integration, on the local MySQL in a scratch schema: both migration passes on empty and existing schemas, unique keys, shared and personal data kept apart,
  interrupted jobs.
- A small test application inside `server-core` proves that adding the dependency is enough.
- ArchUnit rules are published for applications to run in their own builds.

The same integration tests run against a scratch schema on the server's MariaDB before the first deployment.
The database address and login come from an untracked file, and tests refuse any schema whose name doesn't end in `_test`.

## Decisions

| # | Decision | Outcome |
|---|---|---|
| D1 | Errors use real status codes; `IllegalArgumentException` is a server error | Accepted |
| D2 | `open-in-view` off | Accepted |
| D3 | Personal client data is owned by user ID | Accepted |
| D4 | Missed job runs are skipped for now | Accepted |

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | MySQL in development: portable SQL, one driver for both |
| 3   | 2026-12-24 | Approved |
| 4   | 2026-12-24 | Database features moved to `server-core-db`; schema name check |
