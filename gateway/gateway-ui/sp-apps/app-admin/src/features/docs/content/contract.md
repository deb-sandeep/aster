# Application-Aster Contract

How an application is developed, configured and docked to Aster: what it must do, what it gets, and code to start from.

This is for whoever builds an application. [Aster Architecture](architecture.md#aster-architecture) explains what the platform is and why, and
[Scripts](scripts.md#scripts) each command in full.

The examples come from the sample application in `apps/sample-app`, unless they say otherwise. It is the pattern for new ones: when this text and the sample
leave a question open, look there.

## The agreement in short

What the two sides owe each other, and which parts of it can be left to the core libraries.

![An application consists of a release, with its manifest, pages and server, and of its own configuration, schema, data, logs and status outside of it. The gateway reads the manifest, serves the pages and calls the server. launchd starts and stops the server](figures/fig-docking.svg)

### Three levels

The contract is small. The libraries and scripts ask for more, and give more.

| Level | Asks for | If you don't follow it |
|---|---|---|
| **The contract** | A valid `app.json`, a server on `127.0.0.1`, a health check, the user taken from headers | The gateway doesn't host the application |
| **Server core and client core** | The structure on these pages | You write errors, jobs, settings, logs and the frame of the pages yourself |
| **The scripts** | The folders, names and build results of [Project layout](#project-layout) | `aster-build` and `aster-deploy` refuse |

The scripts need a Java server with server core, and pages built with npm. The gateway itself would also host an application without a server, or one in another
language, but nothing deploys such an application yet.

### What an application owes

The rules, and who notices when one is broken.

| Rule | Checked by |
|---|---|
| Describe itself in `app.json`, completely and without unknown fields | `aster-build`, and the gateway |
| Listen on the port in `app.json`, only on `127.0.0.1` | Health check for the port. **Nobody** for the address, but server core sets it |
| Answer the health check with 200 | `aster-activate`, and the gateway every 5 seconds |
| Know the user only from the `X-Aster-*` headers. No login or password of its own, except keys for programs as in the AI hub | Nobody |
| Give every API an access rule, and check in code what depends on data | The gateway applies the rules. Nobody checks that they are right |
| Use only its own schema, `aster_<id>` | The database login, which can't use others |
| Write only to its own folders in `data/`, `logs/`, `status/`, `alerts/` and `mail/` | Nobody |
| Use another application only through its API | Nobody |
| Stop within 20 seconds when asked | `launchd` ends it after 30 |
| Keep passwords and addresses out of the repository | The pre-commit hook finds common cases |

### What it can rely on

What the platform promises in return.

- **Every request was checked** against the rules in `app.json` before the application sees it.
- **The `X-Aster-*` headers are true.** The gateway removes those that a browser sent.
- **Paths are plain.** Those with `..`, `//`, `;` or encoded slashes never arrive.
- **Changes come from Aster's own pages.** If the user is logged in, the gateway refuses those that another web site asks for.
- **A user's ID never changes** and is never given to somebody else. Refer to users by ID in the data: the name is for showing.
- **The server is started again** after a crash and after a reboot, unless an admin stopped it.
- **`config/<id>/` and `data/<id>/` survive** each deployment and each way back.
- **The contract only grows.** An application that works today goes on working.

## The manifest file

`app.json` is all that the gateway knows about an application.

It is in the application's folder, `apps/<id>/app.json`. This is the whole file of the sample:

```json
{
  "contract": 1,
  "id": "sample-app",
  "name": "Sample",
  "version": "1.2.0",
  "section": "Platform",
  "server": { "port": 9101 },
  "spas": [
    { "id": "board", "name": "Board", "icon": "journals", "color": "#c7fdca", "access": "open" },
    { "id": "control", "name": "Control", "icon": "sliders", "color": "#c7f3fd", "access": "login" }
  ],
  "tiles": [
    { "spa": "control", "path": "/jobs", "name": "Jobs", "icon": "clock-history", "color": "#fde9c7", "access": "role:operator" }
  ],
  "roles": [ "operator" ],
  "api": {
    "access": "role:operator",
    "rules": [
      { "path": "/Board/**", "access": "open" },
      { "methods": [ "GET" ], "path": "/ClientDataStore/Shared/**", "access": "open" },
      { "path": "/ClientDataStore/Personal/**", "access": "login" },
      { "methods": [ "GET" ], "path": "/NVPConfig/**", "access": "login" },
      { "methods": [ "GET" ], "path": "/Job/**", "access": "login" }
    ]
  }
}
```

A field that Aster doesn't know is an error, so that a misspelt one can't silently drop an access rule. The exact definition is `core/contract/app.schema.json`.

### Identity and server fields

Who the application is, and how its server runs.

| Field | Meaning |
|---|---|
| `contract` | Always `1` |
| `id` | Up to 32 lowercase letters, digits and hyphens, starting with a letter. Not `gateway`. **It never changes:** folders, addresses, schema and granted roles depend on it |
| `name` | For people, up to 40 characters. Names the group if the application has several tiles |
| `version` | Three numbers, such as `1.2.0`. Each deployment needs a new one |
| `section` | Section of the launchpad. Use the name of an existing one to join it |
| `server.port` | 1024 to 65535, and different from every other application's |
| `server.maxHeapMb` | Memory for Java's objects. Default: 256. The whole process takes more |
| `server.healthPath` | Default: `/actuator/health`, which server core provides |

**The port is in two places.** The manifest tells the gateway where to call, and `server.port` in the server's configuration where to listen. A
[test](#manifest-test) keeps them equal.

### Pages and tiles

Which SPAs there are, and what shows on the launchpad.

| Field | Meaning |
|---|---|
| `spas[].id` | Part of the address, `/apps/<id>/<spa>/`, and name of the folder with the built pages |
| `spas[].name`, `color` | Text and colour of the tile. The colour is written like `#c7f3fd` |
| `spas[].icon` | A [Bootstrap icon](https://icons.getbootstrap.com), without the `bi-` |
| `spas[].access` | Who may open the pages |
| `spas[].tile` | `false` leaves out the SPA's tile. Default: `true` |
| `tiles[]` | More tiles. Each opens one page, `path`, inside the SPA `spa` |
| `tiles[].access` | Optional. It can only narrow: the user needs the SPA's access as well |

- An application with one tile stands alone in its section. With several, they form a group.
- Make an SPA for a group of users or a purpose, not for each page. Going from one SPA to another loads everything again.

### Access rules

Who may call which API, decided before the application is asked.

| Access | Allows |
|---|---|
| `open` | Everybody, also without login |
| `login` | Every user who is logged in |
| `role:<name>` | Users with that role in this application. The name must be in `roles` |

- **The first rule that matches counts.** If none does, `api.access` applies. Make that the strictest one, so that a forgotten API is closed, not open.
- **`path` is what the application sees**, without `/api/<id>`. `*` is one part of a path, and `**` any number of them: `/Board/**` covers `/Board` and
  everything below.
- **`methods`** limits a rule to some methods. Without it, the rule is for all. `HEAD` follows the rules for `GET`.
- **An admin of Aster has every role** of every application.
- **The access of an SPA or tile protects no data.** Only the API rules do.

**Server core adds APIs to every server.** Decide about each of them. The rules in [the sample's manifest](#the-manifest-file) are a good start.

| Path | Gives | What core checks by itself |
|---|---|---|
| `/NVPConfig/**` | Settings | Nothing for reading, a login for changing |
| `/ClientDataStore/Shared/**` | Choices saved for all | Nothing, not even for changing |
| `/ClientDataStore/Personal/**` | A user's own saved choices | A login. Everybody gets only their own |
| `/Job/**` | Jobs, their history and errors | A login, also for running a job or deleting history |

## The gateway's side

How requests, health and jobs travel between the gateway and an application. Server core and client core already do most of this.

### Addresses

What the browser asks for, and what arrives.

| Address in the browser | Answered by |
|---|---|
| `/apps/<id>/<spa>/...` | The gateway, from the release's `ui/<spa>/` |
| `/api/<id>/...` | The application's server, without `/api/<id>` |
| `/api/gateway/...` | The gateway |

So `/api/sample-app/Board/Note` arrives at the server as `/Board/Note`. `/api/<id>/actuator/...` is never passed on.

**For pages:**

- An address without a file gets the SPA's `index.html`, so every page can be bookmarked and reloaded.
- **Unless it ends like a file name.** `/notes/7` works, but `/releases/1.2.0` or `/files/list.txt` gives 404 when it is reloaded. Put such values into the
  query: `/files?name=list.txt`.
- Files with a hash in the name, as Angular's build makes them, are kept by browsers for a year. They ask about all others each time.

**For the API:** uploads, long answers and WebSockets pass through, without a limit in the gateway, except that a message of a WebSocket can have 64 KB. The gateway checks who connects, and from
which page, but only at the start: logging out doesn't end a WebSocket, so end it yourself every few minutes, and let the page connect again. The AI hub has an example.

### Request headers

What the gateway tells the application about each request.

| Header | Content |
|---|---|
| `X-Aster-Request-Id` | ID of the request, for the log |
| `X-Aster-User-Id` | The user's permanent ID, a number. Missing for a guest |
| `X-Aster-User` | The login name. Missing for a guest |
| `X-Aster-Roles` | The user's roles **in this application**, separated by commas. Can be empty |
| `X-Forwarded-Proto` | `https`, or `http` for a program that uses the [AI hub](#using-ai-models) without it. Missing if the request didn't come through Caddy |
| `X-Forwarded-For` | The address of the device |

With server core, use [`CurrentUser`](#who-is-asking) instead of the headers. They can be trusted only because nobody outside the machine reaches the server. That is why
it must listen on `127.0.0.1`.

### Answers and errors

The form of every answer, successful or not.

```json
{
  "data": null,
  "executionResult": {
    "status": "ERROR",
    "message": "Note 99 not found",
    "errorId": "505119b2535e"
  }
}
```

- `data` holds the result. `status` is `OK` or `ERROR`, and `message` is fit for the user.
- `errorId` is the request ID. It finds the entry in the log.
- The HTTP status is the real one, never 200 for an error.

Server core makes this form and client core reads it. The gateway passes on whatever the application answers, and uses the same form for its own errors:

| Status | From the gateway |
|---|---|
| 400 | The path isn't plain |
| 401 | The rule needs a login |
| 403 | The user doesn't have the role, or another web site asked |
| 404 | There is no such application |
| 503 | The application's server doesn't answer |

### Health check

How Aster knows that an application works.

The gateway calls `healthPath` every 5 seconds. **Only the status 200, within 2 seconds, means healthy.** A deployment waits up to 60 seconds for the first one,
and otherwise goes back to the release before.

With server core there is nothing to do. The answer already covers the database. To add a check of your own, make a bean:

```java
@Component
public class TroubleMaker implements HealthIndicator {

    private volatile boolean isHealthy = true ;

    @Override
    public Health health() {
        return isHealthy ? Health.up().build() : Health.down().build() ;
    }
}
```

Report only what makes the application itself useless. A machine elsewhere that doesn't answer is a failed [job](#writing-a-job) or an error message, not bad health:
a deployment would be undone because of it.

### Job status files

How a failed or late job gets onto the launchpad.

Each job has a file `$ASTER_HOME/status/<id>/<job>.json`. Server core writes them for its jobs. This one is from the sample:

```json
{
  "job": "tidy",
  "overall": "ok",
  "headline": "3 notes deleted",
  "last_run": {
    "start": "2026-12-24T21:00:00.012Z",
    "end": "2026-12-24T21:00:00.094Z"
  },
  "next_scheduled": "2026-12-25T21:00:00Z",
  "detail": { "deleted": 3 }
}
```

| Field | Meaning |
|---|---|
| `overall` | `ok`, `running` or `failed`. Anything else counts as failed |
| `headline` | One line about the last run, for the admin pages |
| `next_scheduled` | If it is more than 5 minutes ago and `overall` is `ok`, the job is overdue. `null` if there is no schedule |
| `detail` | Anything else worth keeping |

An application without server core can write such files itself. Write to another name first and then rename, so that the gateway never reads half a file.

**With server core, the folder belongs to core.** When the server starts, it deletes the files of jobs that aren't in its configuration. So a script beside the
server can't report there by itself: let a job of the server run the script.

### Alert files

How an application says that something needs attention.

Each event is a file of its own in `$ASTER_HOME/alerts/<id>/`. Server core writes them: see [Raising an alert](#raising-an-alert). This one is from the sample:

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

| Field | Meaning |
|---|---|
| `event` | `raise` or `resolve`. For `resolve`, only `key` and `at` are needed |
| `key` | Names the problem within the application. Letters, digits, `.`, `_`, `/` and `-`, up to 100 |
| `severity` | `info`, `warning`, `error` or `critical` |
| `title` | One line, up to 200 characters. It is also mailed |
| `detail` | Plain text. Optional |
| `link` | A page of the application, as `<spa>/<path>`. Optional |
| `role` | Users with this role in the application see it too. Without it, only admins do |
| `at` | When it happened |

- **The gateway takes them in every 5 seconds**, in the order of their names, and deletes them. So begin the name with the time, end it with `.json`, and as
  with job status files, write to another name first and then rename.
- **The same key again**, while the problem lasts, adds an occurrence. After `resolve`, it is a new alert.
- A file that isn't valid is renamed to `.bad`, and the gateway's log says why.

### Mail folders

How an application sends a mail to the owner of Aster.

Each mail is a folder of its own in `$ASTER_HOME/mail/<id>/`, with a `mail.json` and the files that it names. Server core writes them: see
[Sending a mail](#sending-a-mail).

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

| Field | Meaning |
|---|---|
| `id` | Names the mail within the application. Letters, digits, `.`, `_`, `/` and `-`, up to 100. **The same one is sent only once** |
| `subject` | One line, up to 200 characters |
| `text`, `html` | At least one. Without `text`, the gateway makes it from the HTML |
| `inline` | Images that the HTML shows as `cid:<name>`. Optional |
| `attachments` | Other files. Optional |
| `link` | A page of the application, as `<spa>/<path>`, added below the text. Optional |
| `at` | When it was written |

- **Write the folder as `<name>.tmp`, then rename it to `<name>.mail`.** The gateway takes them in every 5 seconds, in the order of their names, and deletes them.
- **There is no recipient.** An admin sets it for all of Aster.
- A mail has at most 15 MB, and an application sends at most 30 an hour. More wait.
- One that isn't valid is renamed to `.bad`, and the gateway's log says why.

### Starting and stopping

How the server is run on the machine, and what it has to expect.

`launchd` runs this command, made from the manifest. In `data/<id>/`, not in the release:

```bash
java -Xmx256m -jar $ASTER_HOME/apps/<id>/current/server/app.jar \
     --aster.home=$ASTER_HOME \
     --spring.config.additional-location=file:$ASTER_HOME/config/<id>/
```

- **Stopping:** the server is asked to end, and killed after 30 seconds. Server core gives requests 20 of them, and jobs 18.
- **Crashing:** it is started again, at the earliest 10 seconds after the last start.
- **What it prints** goes to `logs/<id>/launchd.log`. The real log is `app.log`, beside it.
- **There is no terminal around it.** Settings of your shell, such as `PATH`, don't apply. Give programs that the server calls by their full path.

## Project layout

Where everything is in the repository, and the names that the scripts expect.

```tree
apps/<id>/
├── app.json                         manifest
├── docs/feature-enhancements/       records of what was built, and why
├── <id>-server/
│   ├── pom.xml
│   ├── config.example/              template of the external configuration
│   └── src/main/
│       ├── java/com/sandy/aster/<app>/
│       └── resources/
│           ├── config/              packaged configuration
│           └── db/migration/        changes to the schema
└── <id>-ui/
    ├── package.json, package-lock.json
    ├── angular.json
    ├── proxy.<spa>.json             for development
    └── sp-apps/app-<spa>/src/       one folder for each SPA
```

`aster-build` relies on these:

| It runs | And expects |
|---|---|
| `mvn package` in `<id>-server/` | `target/app.jar`. The tests must pass, on both databases |
| `npm ci` and `npm run build` in `<id>-ui/` | `dist/<spa>/index.html` for each SPA in the manifest |

**Don't name another folder `config`.** Git ignores all of them except `src/main/resources/config/`, because they could hold passwords. A Java package of that name
would be missing in the build, which uses only what is committed.

## Developing the server

A server with server core, from the project file to its tests.

### The Maven project

One parent, one dependency, and three settings that matter.

```xml
<parent>
    <groupId>com.sandy.aster</groupId>
    <artifactId>aster-parent</artifactId>
    <version>1.5.0</version>
    <relativePath/>
</parent>

<artifactId>sample-app-server</artifactId>
<version>1.0.0</version>

<properties>
    <server-core.version>1.5.0</server-core.version>
    <!-- The same code gives the same jar, so a UI-only release needs no restart -->
    <project.build.outputTimestamp>2026-01-01T00:00:00Z</project.build.outputTimestamp>
</properties>

<dependencies>
    <dependency>
        <groupId>com.sandy.aster</groupId>
        <artifactId>server-core</artifactId>
        <version>${server-core.version}</version>
    </dependency>
    <dependency>
        <groupId>com.sandy.aster</groupId>
        <artifactId>server-rules</artifactId>
        <version>${server-core.version}</version>
        <scope>test</scope>
    </dependency>
</dependencies>

<build>
    <finalName>app</finalName>
</build>
```

The sample's `pom.xml` also has Lombok, Spring's test starter and the `spring-boot-maven-plugin`. Copy it whole.

- **`finalName` must be `app`**, for the scripts.
- **Leave the version in `pom.xml` alone.** Only the one in `app.json` counts. A new one here would change the jar, and so restart the server for nothing.
- **Use released versions of core.** `git tag` lists them. `aster-build` refuses development versions, which end in `-SNAPSHOT` or `-dev`.

The main class has nothing special. Core sets itself up:

```java
@SpringBootApplication
public class SampleServer {

    public static void main( String[] args ) {
        SpringApplication.run( SampleServer.class, args ) ;
    }
}
```

### Packages and layers

Which class goes where, and what it may use.

```tree
com.sandy.aster.<app>
├── <App>Server
├── dao/<domain>/                    entities
│   └── repo/                        repositories
├── service/<domain>/                logic, jobs, settings, transactions
└── endpoints/rest/<feature>/        APIs
    └── vo/                          what they answer
        └── reqres/                  what they are sent
```

`server-rules` checks these in each build:

- Endpoints use services, and services use the dao, never the other way round.
- APIs don't use repositories. Otherwise a job couldn't share the logic.
- `@Transactional` is only in `service`.
- Dependencies come through the constructor: no `@Autowired` or `@Value` on a field.
- Nothing uses core's packages named `internal`.

### An API from table to answer

All the parts of one small feature, from the bottom up.

**1. The table**, in `db/migration/V1__note.sql`. Flyway runs it when the server starts:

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

- Name engine, character set and collation each time. The SQL must run on MySQL 8.4 and MariaDB, so no `JSON` columns and no `RETURNING`.
- **Never change a script that was deployed.** Flyway notices, and the server doesn't start. Add `V2__...sql` instead.
- Tables named `core_*` are core's.

**2. The entity and its repository**, in `dao`:

```java
@Data
@Entity
@Table( name = "note" )
public class Note {

    @Id
    @GeneratedValue( strategy = GenerationType.IDENTITY )
    private Integer id ;

    private String text ;
    private String author ;
    private boolean done ;
    private Instant createdAt ;

    // Null until the note is done
    private Instant doneAt ;
}

public interface NoteRepo extends JpaRepository<Note, Integer> {

    /** Open notes first, and the newest first in each part. */
    List<Note> findAllByOrderByDoneAscIdDesc() ;
}
```

Core never lets Hibernate create or change tables. Times are saved in UTC.

**3. The service**, with the logic and the transaction:

```java
@Service
@RequiredArgsConstructor
public class NoteService {

    private final NoteRepo noteRepo ;
    private final NoteSettings settings ;

    @Transactional
    public Note addNote( String text, String author ) {
        if( noteRepo.countByDoneFalse() >= settings.getMaxOpenNotes() ) {
            throw new ConflictException( "The limit for open notes is " + settings.getMaxOpenNotes() +
                                         ". Finish one first." ) ;
        }
        Note note = new Note() ;
        note.setText( text.strip() ) ;
        note.setAuthor( author ) ;
        note.setCreatedAt( Instant.now() ) ;
        return noteRepo.save( note ) ;
    }
}
```

Keep transactions short. MariaDB cancels one that locks a row which another has changed since it began.

**4. The API**, which only translates. A request is checked by its annotations:

```java
public record AddNoteReq( @NotBlank @Size( max = 512 ) String text ) {}

@RestController
@RequestMapping( "/Board/Note" )
@RequiredArgsConstructor
public class NoteAPIs {

    private static final String GUEST = "Guest" ;

    private final NoteService noteService ;
    private final CurrentUser currentUser ;

    @PostMapping
    public ResponseEntity<AR<NoteVO>> addNote( @Valid @RequestBody AddNoteReq req ) {
        String author = currentUser.get().map( AsterUser::loginName ).orElse( GUEST ) ;
        return AR.success( new NoteVO( noteService.addNote( req.text(), author ) ) ) ;
    }
}
```

- The path is the one in `app.json`, without `/api/<id>`.
- Answer with a VO, not the entity. Outside the service, an entity can't load anything more from the database.

**5. The rule** in `app.json`:

```json
{ "path": "/Board/**", "access": "open" }
```

### Who is asking

The current user, and checks that a rule can't express.

| `CurrentUser` | Gives |
|---|---|
| `get()` | The user, or empty for a guest |
| `isLoggedIn()`, `hasRole( role )` | Yes or no |
| `requireLogin()` | The user. For a guest, the answer is 401 |
| `requireRole( role )` | The user. Without the role, the answer is 403 |

Use `app.json` for what depends only on the address. Use code for what depends on the data, such as "only the author may delete a note", or to have a name for the log:

```java
@PostMapping( "/Tidy/FailNext" )
public ResponseEntity<AR<String>> failNextTidy() {
    String user = currentUser.requireRole( "operator" ).loginName() ;
    tidyJob.failNext() ;
    log.info( "The next tidy run will fail, asked by {}", user ) ;
    return AR.success() ;
}
```

A job has no current user.

### Reporting failures

Throw an exception, and core makes the answer.

| Exception | Status | For |
|---|---|---|
| `InvalidRequestException` | 400 | A missing or wrong value |
| `NotLoggedInException` | 401 | Usually by `requireLogin()` |
| `NotAllowedException` | 403 | Usually by `requireRole()` |
| `NotFoundException` | 404 | Something that doesn't exist |
| `ConflictException` | 409 | A correct request at the wrong time |
| any other | 500 | "System error" for the user. The details are only in the log |

```java
@Transactional
public Note markDone( int id ) {
    Note note = noteRepo.findById( id ).orElseThrow(
            () -> new NotFoundException( "Note " + id + " not found" ) ) ;
    if( !note.isDone() ) {
        note.setDone( true ) ;
        note.setDoneAt( Instant.now() ) ;
    }
    return note ;
}
```

- Users see the message of the first five, so write it for them.
- Don't catch exceptions in an API only to make an answer. It would hide them from the log.

### Adding a setting

A value that can change while the server runs.

```java
@Getter
@Component
@NVPConfigGroup( groupName = "Notes" )
public class NoteSettings {

    @NVPConfig( description = "Most notes that can be open at a time" )
    private int maxOpenNotes = 50 ;

    @NVPConfig( description = "Days to keep a finished note" )
    private int keepDoneDays = 30 ;
}
```

- The first value is the default, and there must be one. It is saved at the first start. Changing it in the code later doesn't change what is saved.
- Fields can be text, `int`, `long`, `double`, `boolean`, `LocalDate`, `LocalTime`, `LocalDateTime`, or a list of texts.
- Read the field each time it is needed, through its getter. A copy wouldn't change.
- A method marked `@NVPConfigChangeListener` in the same class is called after a change.
- A page changes it with `PUT /NVPConfig/Notes/maxOpenNotes` and `{ "value": "40" }`.

**Never put a password here.** The API shows every setting. Passwords go into the [external configuration](#external-configuration).

### Writing a job

A class for the work, and a few lines of configuration for the rest.

```java
@Component
@RequiredArgsConstructor
public class TidyJob extends AsterJob {

    private final NoteService noteService ;

    @Override
    public String executeJob( JobContext ctx, JobState state ) {
        int count = noteService.deleteOldNotes() ;
        ctx.detail( "deleted", count ) ;
        return count + ( count == 1 ? " note deleted" : " notes deleted" ) ;
    }
}
```

In `config/jobs.yaml`, which `application.properties` imports:

```yaml
aster:
  jobs:
    tidy:
      type: TidyJob
      description: Deletes notes that were finished some time ago
      schedule: 0 30 2 * * ?
    slow:
      type: SlowJob
      description: Takes 15 seconds
      data:
        seconds: 15
```

| Setting | Meaning |
|---|---|
| the key, such as `tidy` | Name of the job: lowercase letters, digits and hyphens |
| `type` | The class, without its package |
| `schedule` | Second, minute, hour, day, month, weekday, in the server's time zone. Without it, the job runs only when asked |
| `active` | `false` turns the job off. Default: `true` |
| `data` | Values for this job, read with `ctx.data( "seconds" )` or `ctx.requireData( "seconds" )` |

- **Success is returning, failure is throwing.** An exception that is caught and only logged makes a failed job look fine.
- **The object is shared by all runs**, so keep what belongs to one run in local variables.
- **A job that takes longer than 18 seconds can be cut off** when the server stops. It must be able to run again after that.

**For work in steps**, save the progress after each one. This job isn't in the sample. It imports each day once, also after a failure in between:

```java
@Override
public String executeJob( JobContext ctx, JobState state ) {
    LocalDate last = state.getDate( "lastDay" ) ;
    LocalDate day = last == null ? LocalDate.parse( ctx.requireData( "first-day" ) )
                                 : last.plusDays( 1 ) ;
    int count = 0 ;
    for( ; day.isBefore( LocalDate.now() ); day = day.plusDays( 1 ) ) {
        importService.importDay( day ) ;
        state.set( "lastDay", day ) ;
        ctx.checkpoint() ;
        count++ ;
    }
    ctx.detail( "days", count ) ;
    return count + " days imported" ;
}
```

Without `checkpoint()`, the state is saved only if the whole run succeeds.

### Raising an alert

For what somebody should know, even if nobody looks at the application.

**A failed or overdue job, and a server that is down, are reported without your help.** Raise an alert only for what the gateway can't see. The sample does it
when its board is full:

```java
alerts.raise( Alert.of( Severity.WARNING, BOARD_FULL, "The board is full" )
                   .withDetail( "Somebody couldn't add a note. Finish some, or raise the limit." )
                   .withLink( "board/" ).withRole( "operator" ) ) ;
```

`Alerts` is a bean of server core, from version 1.3.0. When the problem is over, end it. That does nothing if there was none:

```java
alerts.resolve( BOARD_FULL ) ;
```

| Severity | For | Mailed |
|---|---|---|
| `INFO` | Good to know | No |
| `WARNING` | Can wait until tomorrow | In a summary, once a day |
| `ERROR` | Something doesn't work | At once |
| `CRITICAL` | Data or the whole application is at risk | At once |

- **One key for each problem**, not for each time it happens. Put what changes, such as a number, in the title or detail.
- **Nothing private in the title.** Mails leave the house. The detail stays on the page.
- Raising never fails, and works while the gateway is down. It isn't undone if the transaction around it is.

### Sending a mail

For something to read or do, with its whole content.

This isn't in the sample:

```java
mails.send( Mail.of( "monthly-report/2027-01", "Report for January" )
                .withHtml( html ).withImage( "chart.png", png )
                .withAttachment( "report.pdf", pdf ).withLink( "board/reports" ) ) ;
```

`Mails` is a bean of server core, from version 1.4.0. For a problem that begins and ends, use an [alert](#raising-an-alert) instead.

- **Make the ID from what the mail is about**, such as the month. Then a job that runs again doesn't send it twice.
- **It fails if the mail can't be written**, and so does the job that sends it. If it succeeds, the gateway sends the mail as soon as it can.
- **It leaves the house.** Include only what has to be read there.
- **Mail programs know little CSS.** Use tables, and `style` attributes instead of classes. Escape what comes from the database, for example with Spring's `HtmlUtils.htmlEscape`.

### Files and other machines

Where the server may write, and what macOS can forbid.

Files that the application owns go into `$ASTER_HOME/data/<id>/`. Ask core for the place, so that it is right in development and tests too. This class isn't in the
sample:

```java
@Component
public class ReportFiles {

    private final Path folder ;

    public ReportFiles( AsterProperties aster ) {
        this.folder = aster.home().resolve( "data" ).resolve( aster.appId() ).resolve( "reports" ) ;
    }

    public void save( String name, String text ) throws IOException {
        Files.createDirectories( folder ) ;
        Files.writeString( folder.resolve( name ), text ) ;
    }
}
```

- **`data/` isn't in any backup.** Keep there what can be made again, or look after its backup yourself.
- **Never write into the release.** The next deployment replaces it.
- **Other machines on the network:** macOS can block a background program from reaching them until somebody allows it, once, at the server's own screen. The sample's
  `reach` job tests this.

### Using AI models

Ask the AI hub, never a provider directly. Programs outside Aster use it in the same way.

An admin adds the application on the hub's page "Applications", which gives it a key. There is also its routing: a request names a **root**, and the hub decides which
model answers. So a better or cheaper model needs no new release.

```bash
curl http://<server>/ai/v1/Ask \
  -H "Authorization: Bearer $AI_HUB_KEY" \
  -H "Content-Type: application/json" \
  -d '{ "root": "default", "prompt": "Explain osmosis in two lines", "purpose": "explain" }'
```

The answer is in `data.text` or, if the request had a JSON schema in `schema`, in `data.json`. Errors look as in [Answers and errors](#answers-and-errors).

| Call | For |
|---|---|
| `POST /ai/v1/Ask` | Asks, and waits for the answer. Allow 5 minutes |
| `POST /ai/v1/Job` | Asks, and returns an ID at once. `"when": "today"` or `"whenever"` waits for free models instead of paying |
| `GET /ai/v1/Job/{id}?wait=30` | A job, with its answer when it has ended |
| `DELETE /ai/v1/Job/{id}` | Cancels it |
| `GET /ai/v1/Usage` | Own use, and what is left of the budget |
| `POST /ai/v1/chat/completions` | The same in OpenAI's format, for libraries that know only that. `model` is the root |

- **An application on Aster's server** uses `http://localhost/ai/v1/`, so that nothing crosses the network.
- **Keep the key in the external configuration**, like a password.
- **Set `purpose`** to a short word. Reports then show what the money was spent on.
- **Set `id`** to an ID of your own if you may ask twice, such as after a restart. The same one again returns the first job.
- **Images** go into `images`, as `{ "type": "image/png", "data": "<base64>" }`. A request can have 20 MB.
- **Everything that is sent is stored**, and can go to a provider on the internet, unless the root is only for local models.

All fields are described in the repository, in `api-changes.md` of the hub's feature records.

### Speech to text

The AI hub also writes down what somebody says, live or from a recording.

The root must start on a speech model. An admin adds both on the hub's pages.

**A recording** goes to the hub as a form. The text is in `data.text`:

```bash
curl http://<server>/ai/v1/Transcribe \
  -H "Authorization: Bearer $AI_HUB_KEY" \
  -F "root=dictation" \
  -F "hint=moles, stoichiometry" \
  -F "audio=@question.m4a"
```

**Live dictation** shows the text while somebody speaks. The page sends its sound to the hub directly, but the key must never reach a browser. So your server gets a
ticket with the key, and gives the page only that:

```bash
curl http://localhost/ai/v1/Dictation \
  -H "Authorization: Bearer $AI_HUB_KEY" \
  -H "Content-Type: application/json" \
  -d '{ "root": "dictation", "purpose": "question" }'
```

For the page, copy `aster-dictation.js`, and for TypeScript also `aster-dictation.d.ts`, from `shared/dictation/` of `apps/ai-hub`. They need no library:

```typescript
this.dictation = new AsterDictation( {
  url: 'wss://<server>/ai/v1/Dictation/Live',
  getTicket: () => this.api.getTicket(),
  onText: ( settled, newest ) => this.heard.set( { settled, newest } ),
  onDone: text => this.keep( text ),
  onFailed: reason => this.alerts.error( reason ),
} ) ;
this.dictation.start() ;
```

- **Call `start()` directly in the handler of a tap.** Otherwise an iPad stays silent.
- **The page must be on HTTPS**, or on `localhost`. Browsers give the microphone to no other.
- **`newest` can still change.** Show it in grey.
- **Let the speaker check the text** before you send it on with `Ask`.
- **Give a `hint`** with the terms and names of the topic. They are then recognized more often.
- **Recordings are stored**, like everything that is sent to the hub.

### Running other programs

How a job uses programs such as `restic` or `rsync`, without surprises when they hang or the server stops.

Copy the package `service/command` from `apps/home-backup`. It moves to server core when a second application needs it. The paths are settings with defaults:

```java
@ConfigurationProperties( "home-backup.programs" )
public record ProgramPaths( @DefaultValue( "/opt/homebrew/bin/mariadb" ) String mariadb,
                            @DefaultValue( "/opt/homebrew/bin/mariadb-dump" ) String mariadbDump,
                            @DefaultValue( "/opt/homebrew/bin/restic" ) String restic,
                            @DefaultValue( "/usr/bin/rsync" ) String rsync,
                            @DefaultValue( "/usr/bin/ssh" ) String ssh ) {}
```

A class for each program hides its arguments from the rest:

```java
public String query( Path credentials, String sql ) throws IOException, InterruptedException {
    return runner.run( Command.of( programs.mariadb(), login( credentials ), "-N", "-e", sql ) ) ;
}
```

- **`run` returns what the program printed, and throws if it fails**, with the end of its error output as the message. `Command` also takes files for input and output, and a time limit.
- **There is no shell in between**, so nothing in an argument can become a command.
- **Never put a password into an argument.** Every user of the machine can see it. Name a file that contains it.
- **Programs that Java starts reach other machines** if Java itself may. This was tried with programs from Homebrew, which macOS blocks when `launchd` starts them
  directly.
- For tests, name small scripts as the programs, as in `src/test/resources/programs/` of `home-backup`.

### Answering with a file

An API for a picture or a download, instead of data.

```java
@GetMapping( "/Image/{date}/{time}" )
public ResponseEntity<Resource> getImage( @PathVariable String date, @PathVariable String time ) {
    Path file = screenshotService.getImage( date, time ) ;
    ContentDisposition name = ContentDisposition.inline().filename( file.getFileName().toString() ).build() ;
    // An image never changes. Private, since only users who are logged in may see it
    return ResponseEntity.ok()
            .contentType( MediaType.IMAGE_PNG )
            .cacheControl( CacheControl.maxAge( Duration.ofDays( 30 ) ).cachePrivate() )
            .header( HttpHeaders.CONTENT_DISPOSITION, name.toString() )
            .body( new FileSystemResource( file ) ) ;
}
```

- This is from `home-backup`. Only success looks like this: an exception still gives the [usual answer](#answers-and-errors).
- **Never make a path from what the browser sent.** Read it as what it should be, here a date and a time, and build the file name from that.
- In a page, use the address as the `src` of an image: `/api/<id>/...`. The browser sends the session along.

### Tests that every server has

Three that keep the contract, beside those for the application's own logic.

**The structure**, checked by `server-rules`:

```java
@AnalyzeClasses( packages = "com.sandy.aster.sample", importOptions = ImportOption.DoNotIncludeTests.class )
class ArchitectureTest {
    @ArchTest static final ArchTests rules = ArchTests.in( AsterRules.class ) ;
}
```

#### Manifest test

Keeps `app.json` and the server's own configuration equal.

```java
@Test
void theManifestMatchesTheServer() throws Exception {
    Manifest manifest = Manifest.read( Path.of( "../app.json" ) ) ;
    assertThat( manifest.id() ).isEqualTo( env.getProperty( "aster.app-id" ) ) ;
    assertThat( Files.readString( Path.of( "src/main/resources/config/application.properties" ) ) )
            .contains( "server.port=" + manifest.server().port() + "\n" ) ;
}
```

`Manifest.read` also reports every mistake in the file.

#### Tests with a database

Run on the development database, and before a deployment on the server's too.

```java
@SpringBootTest( webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
                 properties = "aster.home=target/aster-home" )
class SampleServerTest {

    private static TestDb db ;

    @DynamicPropertySource
    static void database( DynamicPropertyRegistry registry ) throws Exception {
        db = TestDb.fresh( "aster_sample_app_test" ) ;
        registry.add( "spring.datasource.url", db::url ) ;
        registry.add( "spring.datasource.username", db::username ) ;
        registry.add( "spring.datasource.password", db::password ) ;
    }
```

- Copy `TestDb` from the sample. It makes an empty schema, whose name must be `aster_<something>_test`.
- **It must read the login from the file named by `aster.test-db`**, as the sample's does. `aster-build` uses that to run the same tests on the server's database.
  A test that ignores it would only pass on the development database twice.
- To act as a user, send the `X-Aster-*` headers, as the gateway would.

## Developing the pages

Angular pages with client core, from the workspace to a call to the server.

### The workspace

What `package.json` and `angular.json` need for Aster.

`<id>-ui/` is one Angular workspace, with a project for each SPA. In `package.json`:

```json
{
  "scripts": {
    "gateway": "node ../../../core/scripts/local/dev-gateway.mjs ../app.json 9100",
    "start:board": "ng serve app-board",
    "build": "ng build app-board && ng build app-control"
  },
  "dependencies": {
    "@aster/client-core": "file:../../../core/client-core/releases/aster-client-core-1.8.0.tgz"
  }
}
```

- `build` must build every SPA of the manifest.
- Take the newest client core in `core/client-core/releases/`.
- Commit `package-lock.json`. The build installs exactly what is in it.

In `angular.json`, for each SPA:

```json
"options": {
  "browser": "sp-apps/app-board/src/main.ts",
  "index": "sp-apps/app-board/src/index.html",
  "tsConfig": "sp-apps/app-board/tsconfig.app.json",
  "baseHref": "/apps/sample-app/board/",
  "outputPath": {
    "base": "dist/board",
    "browser": ""
  },
  "polyfills": [
    "@angular/localize/init"
  ],
  "styles": [
    "node_modules/bootstrap/dist/css/bootstrap.min.css",
    "node_modules/bootstrap-icons/font/bootstrap-icons.min.css",
    "node_modules/@aster/client-core/assets/bootstrap-overrides.css",
    "node_modules/@aster/client-core/assets/styles.css"
  ]
}
```

- **`baseHref` is `/apps/<id>/<spa>/`**, with both slashes. If it is wrong, the page stays empty.
- **`outputPath` is `dist/<spa>`**, with the SPA's ID from the manifest, and without Angular's extra `browser/` folder.
- **The order of the styles matters:** Aster's come after Bootstrap's.

### Starting an SPA

`main.ts` gives a title, a menu and the pages. Client core puts the frame around them.

```typescript
bootstrapAsterApp( {
  appId: 'sample-app',
  title: 'Sample > Board',
  menu: [
    { routePath: '/notes', iconName: 'journals', label: 'Notes' },
  ],
  routes: [
    { path: '', pathMatch: 'full', redirectTo: 'notes' },
    {
      path: 'notes',
      title: 'Notes',
      component: NotesPageComponent,
      providers: [ NotesStore, Alert.AlertService ],
    },
  ],
} ).catch( err => console.error( err ) ) ;
```

- `appId` is the ID in `app.json`. All calls to the server depend on it.
- `index.html` needs only `<app-root></app-root>` in its body.
- Leave out `menu` if there is only one page. A menu entry with a `role` is hidden from users without it.
- `jobsRoute( 'jobs', 'operator' )` in `routes` adds a finished page for the jobs. The role is for those who may run them.

### A page and its store

The page shows, and the store knows and does.

```tree
features/notes/
├── api/note-api.service.ts          calls to the server, and their types
├── state/notes.store.ts             what the page shows, and what it can do
└── pages/notes-page.component.*     the page
```

**The store** holds signals, and belongs to the route. This is a part of the sample's:

```typescript
@Injectable()
export class NotesStore {

  private api = inject( NoteApiService ) ;
  private alerts = inject( Alert.AlertService ) ;

  private notes = signal<Note[]>( [] ) ;

  readonly hideDone = signal( false ) ;
  private shownNotes = computed(
    () => this.hideDone() ? this.notes().filter( n => !n.done ) : this.notes() ) ;

  readonly table = new TableView<Note>( () => this.shownNotes(), {
    text: textColumn( n => n.text ),
    author: choiceColumn( n => n.author ),
    added: dateColumn( n => n.createdAt ),
    done: dateColumn( n => n.doneAt ),
  } ) ;

  async markDone( note:Note ):Promise<void> {
    try {
      await this.api.markDone( note.id ) ;
    }
    catch( e ) {
      this.alerts.error( String( e ) ) ;
    }
    await this.load() ;
  }
}
```

- Everything that a template shows is a signal, a `computed` or an input. Replace a signal's value, and don't change it in place: Angular wouldn't notice.
- `String( e )` is a message fit for the user.

**The page** begins with the title, the toolbar and the place for messages:

```xml
<page-title></page-title>
<page-toolbar>
  <toolbar-action name="Refresh"
                  icon="arrow-clockwise"
                  (action)="store.load()"></toolbar-action>
</page-toolbar>
<alerts-display></alerts-display>

<div class="page-content">
  ...
</div>
```

`page-title` shows the `title` of the route.

### Tables

Every table can be sorted and filtered in its column headers, which come from client core 1.6.0.

Describe the columns in the store, as `table` in [the store above](#a-page-and-its-store). The template takes the headers and the rows from it:

```xml
<table class="table table-sm table-hover notes">
  <thead>
    <tr>
      <th column="text"
          label="Note"
          [table]="store.table"></th>
      <th column="author"
          label="Author"
          [table]="store.table"></th>
    </tr>
  </thead>
  <tbody>
    @for( note of store.table.rows(); track note.id ) {
      ...
    }
    @empty {
      <tr>
        <td colspan="4">{{ store.table.isFiltered() ? 'Nothing matches the filters' : 'No notes' }}</td>
      </tr>
    }
  </tbody>
</table>
```

Import `ColumnHeaderComponent` in the page. A click on a name sorts up, then down, then not at all. The funnel opens the filter:

| Function | For | Filter |
|---|---|---|
| `textColumn` | Texts | Any part of the text. A second function gives the text to search, if it isn't the value |
| `choiceColumn` | A few different values | A list to choose from. A second function gives the label of a value |
| `numberColumn` | Numbers | Lowest and highest. Takes a unit and what to multiply by, such as `'seconds', 1000` for milliseconds |
| `dateColumn` | ISO times | First and last day, in the browser's time zone |

- Return the value to sort by, and not a formatted text. Empty values come last in both directions.
- For days without a time, give `dateColumn` the day with `T00:00:00`. Without it, the browser takes midnight in UTC.
- Rows are sorted and filtered again when their values change. If a button in the row changes the value, the row can move away from it. `plan.store.ts` of Meds Tracker
  shows how rows stay in place.
- Make the table as wide as its content, with `width: auto`. A row is hard to follow across a wide screen.
- **If the rows come in pages,** the browser can't sort them. Use `SearchHead` instead of `TableView`. It calls a function shortly after each change, which reads `sort()` and `filters()` and
  asks the server. History in Admin is an example.
- On the server, `ListConditions` of server core 1.5.0 makes the conditions and the order for such a list:

```java
Specification<AuditEntry> matching = ( entry, query, cb ) -> {
    ListConditions conditions = new ListConditions( cb )
            .contains( entry.get( "target" ), f.target() )
            .oneOf( entry.get( "result" ), f.result() )
            .before( entry.<Instant>get( "at" ), f.to() ) ;
    conditions.sort( query, sort == null ? null : switch( sort ) {
        case TIME   -> entry.get( "at" ) ;
        case TARGET -> entry.get( "target" ) ;
    }, descending, entry.get( "id" ) ) ;
    return conditions.toPredicate() ;
} ;
```

- Let the request name one of an `enum`, as here, and never a column of the database.

### Colours

The style sheet of client core has the colours of the page, from version 1.8.0.

| Variable | Use |
|---|---|
| `--body-background` | The page. The shell sets it |
| `--body-foreground` | The text. The shell sets it |
| `--quiet-foreground` | Notes and labels beside the text that matters, as `color: var( --quiet-foreground )` |

- Don't use a lighter grey for text. The font is thin, and hard to read then.
- Give a white panel a border, because the page is almost white too.

### Dialogs

A dialog is as large as its content, from client core 1.7.0.

```xml
<modal-dialog title="Delete note"
              [width]="400"
              [show]="isAsking()"
              (hide)="isAsking.set( false )"
              (confirm)="delete()">
  The note is deleted for good.
  <span confirm-btn-text>Delete</span>
</modal-dialog>
```

- **Leave out `height`.** The dialog grows with its content, up to the height of the window, and then scrolls.
- **Give a `width` for texts and forms,** because their content has no width of its own. Leave it out for a table, which then sets the width.
- The page owns `show`. `hide` and `confirm` only ask it to close the dialog.
- `[hideFooter]="true"` leaves out the buttons, for a dialog that only shows something.

### Calling the server

A service for each feature, with one short method for each API.

```typescript
@Injectable( {
  providedIn: 'root'
} )
export class NoteApiService extends RemoteService {

  getNotes():Promise<Note[]> {
    return this.getPromise( '/Board/Note' ) ;
  }

  addNote( text:string ):Promise<Note> {
    return this.postPromise( '/Board/Note', { text } ) ;
  }

  markDone( id:number ):Promise<Note> {
    return this.putPromise( `/Board/Note/${id}/Done` ) ;
  }
}
```

- The path is the one in the server's `@RequestMapping`. `RemoteService` adds `/api/<id>`.
- The result is the answer's `data`. A failure is a `RemoteError` with `status`, `errorId` and `data`.
- A last argument of `true` shows the wait dialog during the call.
- If the session has ended, client core leads to the login and back. For a page with unsaved work, register a check with `SessionService.addUnsavedCheck()`: the user is
  then warned first.
- To save an answer as a file, use `DownloadService`.

### Users and roles in a page

Show each user what they can use.

```typescript
protected isOperator = inject( SessionService ).hasRole( 'operator' ) ;
```

```xml
<toolbar-action name="Crash"
                icon="lightning"
                bsStyle="danger"
                [disabled]="!isOperator"
                (action)="store.crash()"></toolbar-action>
```

This is only a convenience. The rule in `app.json` must refuse the call as well.

### Remembering choices

Keep a filter or a heading on the server, for one user or for all.

```typescript
const heading = await this.clientData.getValue( 'shared', CLUSTER, HEADING_KEY, DEFAULT_HEADING ) ;

await this.clientData.put( 'shared', CLUSTER, HEADING_KEY, heading ) ;
```

- `clientData` is client core's `ClientDataStoreService`. `'personal'` instead of `'shared'` is for the user alone, and needs a login.
- Use this rather than the browser's storage, so that it is the same on each device.
- For many choices, declare a tree of them with `defineClusters`, as in the sample's `settings.store.ts`.
- It is for what pages remember. Data that the server works with belongs in tables of its own.

### Pages made without client core

What the gateway itself needs from any set of pages, such as an existing static site.

- A folder with an `index.html`, which becomes `ui/<spa>/` in the release.
- Addresses of scripts, styles and pictures that work below `/apps/<id>/<spa>/`: relative ones, or a `<base href="/apps/<id>/<spa>/">`. One that begins with `/` leads out
  of the application.
- For the scripts, a `package.json` whose `build` puts it all into `dist/<spa>/`, and a server.

Such pages don't have Aster's header, menu or login handling. `GET /api/gateway/Session/Me?app=<id>` tells them who the user is, and
`/login?returnTo=<address>` is the login page.

## Configuring the application

Where each value belongs, and which one wins.

### Where a value belongs

Four places, by who changes the value and when.

| Value | Place | Changes with |
|---|---|---|
| What the gateway must know | `app.json` | A release |
| Defaults that anybody may read, schedules of jobs | `src/main/resources/config/` | A release |
| Passwords, addresses of machines, paths, anything about this one server | `$ASTER_HOME/config/<id>/application.properties` | A restart |
| Values that an admin or user adjusts | [A setting](#adding-a-setting) | At once |

If a value is in both, the external configuration wins over the packaged one.

### Packaged configuration

Two values are required, and the rest has defaults.

`src/main/resources/config/application.properties`:

```properties
aster.app-id=sample-app
server.port=9101
spring.config.import=classpath:config/jobs.yaml
```

The server doesn't start without `aster.app-id` and `aster.home`. The latter comes from the start command, so don't set it here.

Core already sets the address `127.0.0.1`, logs, time zone, database pool and orderly stopping. Change them only for a reason.

### External configuration

What only this server knows. It never enters the repository.

`aster-create-db` writes the file with the database login. Add the application's own values by hand:

```properties
spring.datasource.url=jdbc:mariadb://127.0.0.1:3306/aster_sample_app
spring.datasource.username=change-me
spring.datasource.password=change-me

# Optional: check once an hour that another machine can be reached
aster.jobs.reach.active=true
sample.reach-target=host:port
```

- **List every setting in `config.example/`**, with a dummy value, in the same commit as the code that reads it.
- **Leave the three `spring.datasource` lines in this file.** The backup reads them from here.
- One value of a job can be replaced alone, as above. The others stay as packaged.
- Begin the names of your own settings with the application's name.

A class gets a value through its constructor:

```java
public ReachJob( @Value( "${sample.reach-target:}" ) String target ) {
    this.target = target ;
}
```

The `:` makes it optional, with an empty default. Without it, the server doesn't start until the setting is there, and names it in the log. Prefer that for whatever the
application can't work without.

### Development configuration

The `dev` profile, for the development machine only.

`src/main/resources/config/application-dev.properties` needs only the schema's name changed from the sample's:

```properties
spring.config.import=file:${user.home}/.aster/dev-db.properties
aster.home=${user.home}/.aster/home
spring.datasource.url=jdbc:mariadb://${aster.dev-db.host}:${aster.dev-db.port}/aster_sample_app?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true
spring.datasource.username=${aster.dev-db.username}
spring.datasource.password=${aster.dev-db.password}
```

The schema is created by itself. A deployed server refuses to start with this profile.

To call the server directly, without a gateway in front, let it assume a user:

```properties
aster.dev.user.id=1
aster.dev.user.login-name=asha
aster.dev.user.roles=operator
```

## Running it locally

Two ways to try an application before deploying it.

Both need the [setup of the development machine](scripts.md#setup-once), and use the port 9100. So only one of them can run at a time.

### One application alone

The usual way to work: live pages, and a stand-in for the gateway.

Each command in a terminal of its own, from the repository's folder:

```bash
# The server, on its port
core/scripts/local/aster-env mvn -f apps/sample-app/sample-app-server spring-boot:run -Dspring-boot.run.profiles=dev

# The stand-in for the gateway, on port 9100
cd apps/sample-app/sample-app-ui && ../../../core/scripts/local/aster-env npm run gateway

# The pages of one SPA, on the port in angular.json
cd apps/sample-app/sample-app-ui && ../../../core/scripts/local/aster-env npm run start:board
```

Run `npm ci` in the UI's folder once before, also through `aster-env`. Then open `http://localhost:4201/apps/sample-app/board/`. A change to the pages shows at once.

- `proxy.<spa>.json` sends everything but the SPA's own files to port 9100.
- [`dev-gateway.mjs`](scripts.md#dev-gatewaymjs) applies the API rules of `app.json`. You start as an operator, who has every role. To be somebody else, open `/login`.
- It isn't the gateway: it has no launchpad, and doesn't check the access of an SPA.
- It passes on WebSockets. `ng serve` does so only with `"ws": true` in the proxy's configuration.

In IntelliJ, `.run/` has a configuration for each of these. Add them for a new application.

### Behind the real gateway

To see tiles, access to pages, health and jobs as they will be.

```bash
core/scripts/local/aster-dev-link gateway sample-app
( cd gateway/gateway-ui && ../../core/scripts/local/aster-env npm run build )
( cd apps/sample-app/sample-app-ui && ../../../core/scripts/local/aster-env npm run build )

core/scripts/local/aster-env mvn -f gateway/gateway-server spring-boot:run -Dspring-boot.run.profiles=dev
```

Start the application's server too, and open `http://localhost:9100`. In the `dev` profile, the login only asks who to be. The gateway reads the working copy: a changed
`app.json` counts within seconds, and pages after their next build.

## Docking the application

From an empty folder to a tile on the launchpad.

### Creating an application

Copy the sample, and change what is its own.

1. **Choose** an ID and a free port. The `app.json` files under `apps/` show which are taken. Port 9000 is the gateway's, and 9100 its port in development.
2. **Copy** `apps/sample-app` to `apps/<id>`, without `target/`, `dist/`, `node_modules/` and its feature records. Rename the folders to `<id>-server` and `<id>-ui`.
3. **Change these**, and remove the sample's own features:

| File | Change |
|---|---|
| `app.json` | Everything but `contract` |
| `pom.xml` | `artifactId`, `name`, `description` |
| Java sources and tests | Package, name of the main class, and the package in `ArchitectureTest` |
| `config/application.properties` | `aster.app-id`, `server.port` |
| `config/application-dev.properties` | Schema: `aster_<id>`, with underscores for hyphens |
| `config/jobs.yaml`, `db/migration/`, `config.example/` | The application's own |
| Test with a database | Schema: `aster_<id>_test`, with underscores |
| `package.json` | `name`, and the scripts for each SPA. Then `npm install` for the lock file |
| `angular.json`, `proxy.<spa>.json`, `tsconfig.json` | Names of the SPAs, `baseHref`, `outputPath`, and a free port for each |
| `main.ts` | `appId`, `title` |

4. **Add it** to `modules` in the root `pom.xml`, for the IDE, and to `.run/`.
5. **Start its records** in `apps/<id>/docs/feature-enhancements/`, as `docs/feature-enhancements-guide.md` describes.

A script for this, `aster-new-app`, is planned.

### The first deployment

Once per application, there is a step on the server.

1. **On the server**, create the schema, its login and the configuration:

   ```bash
   $ASTER_HOME/bin/aster-create-db <id>
   ```

2. **Still there**, add the values from `config.example/` to `config/<id>/application.properties`.
3. **On the development machine**, commit, and check that a release can be built:

   ```bash
   core/scripts/local/aster-build <id> --server-db
   ```

4. **Deploy it.** If it isn't healthy within 60 seconds, there is no earlier release to go back to, so it is stopped. The end of its log is shown.

   ```bash
   core/scripts/local/aster-deploy <id>
   ```

5. **In the browser**, as an admin:
   - **Admin > Users:** grant the application's roles. Admins of Aster have them already.
   - **Admin > Launchpad:** move the new tiles where they belong.
   - **Admin > Apps:** check that it is running, and that its jobs have a next run.

There is nothing to register: the gateway finds the release within seconds. The nightly backup includes its schema from then on.

For restore points and restore tests as well, add the schema to `home-backup.database.servers.aster.databases` in home-backup's external
configuration, and restart home-backup. Its first backup is made by the next nightly run, or at once with the job `databases`.

### Later releases

Raise the version, commit and deploy.

1. Raise `version` in `app.json`: the last number for a fix, the middle one for something new.
2. Commit. `aster-build` uses the last commit, and refuses if the application's folder has other changes.
3. `core/scripts/local/aster-deploy <id>`

| What changed | What happens |
|---|---|
| Only pages, tiles, roles or rules | They are live within seconds. Nothing restarts |
| The server's code, port, memory or health address | The schema is saved and the server restarts. Its API answers 503 for some seconds |
| Only the external configuration | No release. Run `aster-ctl restart <id>` |

`aster-rollback <id>` goes back, but [not the database](#changing-the-database).

### When it isn't accepted

What the usual messages and symptoms mean.

| What you see | Reason |
|---|---|
| "has changes that aren't committed" | Commit first. Releases are built from commits |
| "is already on the server. Raise the version" | Each version is deployed only once |
| "has no configuration" | `aster-create-db <id>` wasn't run on the server |
| "The build has no SPA" | `npm run build` doesn't make `dist/<spa>/index.html` for an SPA in `app.json` |
| "Something else uses port" | Another program has the application's port |
| Not healthy after 60 seconds | Often `server.port` and `app.json` differ, or a setting is missing. See `launchd.log` |
| "The previous version stays in use", in the gateway's log | The gateway refused the new `app.json`. **Admin > Apps** shows why |
| "needs 'role:x', which isn't listed in roles" | Add the role to `roles` |
| The page is empty, and scripts give 404 | `baseHref` isn't `/apps/<id>/<spa>/` |
| 401 or 403 for an API that should be open | An earlier rule matches, or none does and `api.access` applies |
| 404 from an API that exists | The path in the server begins with `/api/<id>`. Leave that out |
| 503 | The server is down, or listens on another port |
| The tile says a job is overdue | The job should have run more than 5 minutes ago. Is the server running? |

`aster-ctl logs <id>` shows the end of both logs.

## Changing it later

What to watch when the application, core or the contract moves on.

### Changing the database

Each change must also work with the release before it.

Going back to an earlier release keeps the new schema. So change it in two releases:

| Release | Database | Code |
|---|---|---|
| 1.3.0 | Adds the new column, which may be empty | Uses the new column |
| 1.4.0 | Removes the old column | Hasn't used it since 1.3.0 |

### Newer versions of core

Taken when the application wants them.

- Raise `aster-parent` and `server-core` together in `pom.xml`, or the file name of client core in `package.json`. Test, and deploy as usual.
- A new middle number only adds. A new first number can need changes: they are in the `api-changes.md` files under `core/docs/feature-enhancements/`.
- Nothing forces an update, except a serious security fix.
- Client core 1.6.0 needs server core 1.5.0 if the application has the jobs page. With an older one, that page can't sort its history, and ignores some of the filters.

### A new version of the contract

Fields are only added, and the gateway goes first.

The gateway refuses fields that it doesn't know. So before an application uses a new one, deploy a gateway that knows it. The application's server core must know it
too, since `aster-build` checks the manifest with it.
