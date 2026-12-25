# Server core 1.0.0

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no, first release
**Status:** released (1.0.0). 1.1.0 only renames `server-core-test`; see the migration notes. 1.1.1 fixes lost job
results on MariaDB.

## Summary

What an application can rely on. Everything here stays compatible until 2.0.0. Packages named `internal` are not part of it and can change in
any release. Tested on MySQL 8.4; not yet run on MariaDB.

## Public surface

### Java, in `com.sandy.aster.core`

| Package | Content |
|---|---|
| (root) | `AsterProperties` |
| `api` | `AR`, and `AsterException` with `InvalidRequestException` (400), `NotLoggedInException` (401), `NotAllowedException` (403), `NotFoundException` (404), `ConflictException` (409) |
| `security` | `CurrentUser`, `AsterUser` |
| `log` | `RequestId` |
| `nvpconfig` | `@NVPConfigGroup`, `@NVPConfig`, `@NVPConfigChangeListener`, `NVPManager`, `NVPCfg` |
| `clientdata` | `ClientDataStore`, `ClientDataVO` |
| `job` | `AsterJob`, `JobContext`, `JobState`, `JobManager`, `JobInfo`, `JobRunVO` |
| `manifest` | `Manifest`, `InvalidManifestException` |

`server-core-test` adds `com.sandy.aster.test.AsterRules`.

### Endpoints in every server

The access shown is what core itself enforces. `app.json` can only narrow it.

| Path | Methods | Access |
|---|---|---|
| `/NVPConfig`, `/NVPConfig/{group}` | GET | open |
| `/NVPConfig/{group}/{name}` | PUT | login |
| `/ClientDataStore/Shared/...` | GET, PUT, DELETE | open |
| `/ClientDataStore/Personal/...` | GET, PUT, DELETE | login; always the caller's own data |
| `/Job`, `/Job/Run`, `/Job/Run/{id}` | GET | login |
| `/Job/{name}/Run` | POST | login |
| `/Job/Run` | DELETE | login |

Settings can be read without login unless `app.json` says otherwise, so passwords belong in the external configuration, not in `NVPConfig`.

### Settings

| Setting | Default |
|---|---|
| `aster.app-id`, `aster.home` | Required |
| `spring.datasource.url`, `username`, `password` | Required |
| `aster.jobs.<name>.*` | None |
| `aster.job-history-days` | 90 |
| `aster.job-stop-seconds` | 18 (from 1.2.0) |
| `aster.dev.user.*` | None; `dev` profile only |

### Database

Tables starting with `core_` belong to core, in the application's own schema. The schema's name must start with `aster_`.

## Usage

```xml
<parent>
    <groupId>com.sandy.aster</groupId>
    <artifactId>aster-parent</artifactId>
    <version>1.0.0</version>
    <relativePath/>
</parent>

<dependency>
    <groupId>com.sandy.aster</groupId>
    <artifactId>server-core</artifactId>
    <version>1.0.0</version>
</dependency>
<dependency>
    <groupId>com.sandy.aster</groupId>
    <artifactId>server-core-test</artifactId>
    <version>1.0.0</version>
    <scope>test</scope>
</dependency>
```

Every application has these two tests:

```java
@AnalyzeClasses( packages = "com.sandy.aster.sample", importOptions = ImportOption.DoNotIncludeTests.class )
class ArchitectureTest {
    @ArchTest static final ArchTests rules = ArchTests.in( AsterRules.class ) ;
}

class ManifestTest {
    @Test
    void isValid() throws Exception {
        Manifest.read( Path.of( "../app.json" ) ) ;
    }
}
```

## Client migration notes

From 1.1.0, `server-core-test` is called `server-rules`, and its package is `com.sandy.aster.rules`. The rules are the same.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | Note on the rename in 1.1.0 |
| 3   | 2026-12-24 | 1.1.0 released |
| 4   | 2026-12-24 | 1.1.1 released |
