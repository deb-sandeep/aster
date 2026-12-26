# Backups: databases and screenshots

> Format: see [Feature enhancements README](../../README.md)

**Status:** deployed, version 1.1.1. Has taken over from both old jobs. Deleting at the source is still off: see
[decisions to review](decisions.md)

The first version of home-backup. It replaces two sets of scripts, their `launchd` jobs and their status pages. Each kind of backup is a feature with its own
page and job, and more kinds can follow.

## What it replaces

| | Databases | Screenshots |
|---|---|---|
| Source | Four databases on three servers | A folder on another machine, with a new image every 5 minutes |
| Schedule | Nightly at 02:00, about 3 minutes | Hourly, some seconds |
| Steps today | Dump, store in restic, load a live copy into the local MariaDB, apply retention | List, copy, compare checksums, file by month, **delete at the source** |
| Holds | 20 restore points per database, 195 MB | 125,000 images, 17 GB |

**The stored data stays where it is and as it is.** The application takes over the restic repository and the month folders, so nothing is lost and the old
scripts could take over again. The history of runs starts anew.

## The application

| | |
|---|---|
| ID, port | `home-backup`, 9102 |
| SPA | One, `backup`. Its files need a login, and its data a role |
| Tiles | Overview, Databases, Screenshots, as one group |
| Roles | `operator`: sees the backups, runs jobs and changes settings. `historian`: sees the screenshots, and nothing else |

| Page | Shows |
|---|---|
| Overview | A line for each kind of backup: state, last success, next run, size |
| Databases | Restore points for each database, repository size, results of each run |
| Screenshots | Latest image, totals, files left in staging, and the months |
| Screenshots, month | The calendar: count and midday image for each day |
| Screenshots, week | Day by hour with counts, the images of an hour, and one enlarged with previous, next and save |
| Jobs | Client core's page |

Since 1.2.0, the pages of the screenshots are different: see [the journey](../screenshot-journey/feature-design.md).

Weeks run from Sunday to Saturday, and one that spans two months is split, as today. Day and hour are in the address, so they can be bookmarked.

**Images need a login.** Today everybody on the home network can see them. They go through the API, `/Screenshot/Image/{date}/{time}`, which accepts nothing but a
date and a time. The folder is the only record of which images exist: there is no table to disagree with it.

## Jobs

| Job | Schedule | Does |
|---|---|---|
| `databases` | 02:00 | All databases, then retention, and on Sundays a check of the repository |
| `screenshots` | Hourly | One pull |
| `restore-test` | Monthly | Restores the latest restore point of each database and compares it with its dump |
| `freshness` | Hourly | Fails if a kind of backup is too old: 26 hours for databases, 3 for screenshots, without quiet hours |

`freshness` is needed because a run that was missed while the server was down is not caught up. After the start, the next run is planned as if nothing had
happened, so nobody would notice.

**A new database isn't reported at once.** Since 1.3.3, one that no run has tried yet is only "waiting for the first backup" until 26 hours after the
start of home-backup, which covers the next nightly run. After that, or if its first backup fails, `freshness` fails. If no database has a backup at all, it
fails at once.

### Rules for databases

- A dump counts only if it ends with its completion line.
- The servers are read at the same time, and the databases of one server one after another.
- One database that fails doesn't stop the others. The run then ends as failed, and names it.
- **The run can be cut off**, since it takes longer than the 18 seconds a stopping server gives. Dumps go to a work folder that each run empties first, and stale
  locks in the repository are removed.
- Retention stays: 14 daily, 8 weekly, 12 monthly.
- **There are no live copies any more.** The restore test does their checking. The copies that exist are not deleted by the application. They just stop being
  refreshed.

### Rules for the restore test

- It restores into its own `aster_*` schemas and drops them afterwards.
- The dumps name their database, so those lines are left out, and references to another of the databases are changed to its test schema.
- **Its login can write only to the test schemas.** A dump that slips through can then not replace anything.
- During a backup the rows of each table are counted at the source and kept with the result. The test compares the restored tables with them. A table that changes
  while it is dumped can differ slightly, so differences are shown, and only a missing table or an empty one that had rows fails the test.

### Rules for screenshots

- Images younger than 2 minutes are skipped, since they may still be being written.
- **An image is deleted at the source only after the filed copy has the same SHA-256.** Tests cover each way in which that can fail.
- A different image under a name that already exists stays in staging and fails the run. Nothing is overwritten.

## Server

```
com.sandy.aster.homebackup
├── dao/result/                 BackupResult
├── service/
│   ├── command/                CommandRunner
│   ├── result/                 ResultService
│   ├── database/               DatabaseBackup, MariaDb, Restic, RestoreTest, their jobs
│   ├── screenshot/             ScreenshotPull, ScreenshotArchive, ScreenshotSource, its job
│   └── overview/               BackupKind, FreshnessJob
└── endpoints/rest/             overview, result, database, screenshot
```

- **`CommandRunner`** runs `mariadb-dump`, `mariadb`, `restic`, `rsync` and `ssh`: separate arguments and never a shell, full paths, a time limit, and no password on
  a command line. It ends them when the server stops. It moves to server core if a second application needs it.
- **`backup_result`** has a row for each database or pull: kind, item, start, end, result, bytes, files and message. Pulls that found nothing are left out. Core's
  job history has every run.
- **`BackupKind`** is all that kinds of backup have in common: a name, a job and a state. A new one with such a bean is on the Overview, and its age is watched.

## Configuration

| Setting | Where |
|---|---|
| Servers, database names, credentials files, repository, folders, SSH host | External |
| Schedules | `jobs.yaml` |
| Age limits, retention, minimum age of an image | Settings in the database |

- Credentials stay in files that only the owner can read. The configuration names the files.
- **The restore test has a second database login**, for its test schemas only. The application's own login keeps to its own schema.

### In development

- Jobs are inactive, and run only against test folders and `aster_*` schemas.
- **Deleting at the source is off by default.** Only the server's external configuration turns it on, so a development machine can't delete an original.
- Two weeks of real images, across the end of a month, are in the machine's workspace folder, outside the repository.

## Prototype

macOS blocks Homebrew programs that a user's `launchd` agent starts from reaching the home network. That is why the database job runs as root today. It wasn't
known whether that applies to programs that Java starts, since Java itself has been allowed.

**It doesn't. No root job is needed.** On 2026-12-25 a Java program ran on the server as a normal agent, started in the same way as an Aster application:

| Checked | Result |
|---|---|
| `mariadb-dump` to the three servers | Works directly, also through a relay on `127.0.0.1` |
| Dump, store and restore all four databases | 107 seconds, servers at the same time |
| Restored from restic | Same bytes as the dump, 125 tables, 2.5 million rows, no differences, 9 views work |
| Stopped halfway | No process left. The next run removed the partial dumps and finished |

It used a scratch repository and test schemas, all removed since. If a macOS update blocks the programs again, the relay is the way out: Java opens the connection.

One table of the four databases is MyISAM. It isn't covered by the consistent snapshot, as today.

## Order

| Step | Result |
|---|---|
| 1 | Application without features on the server |
| 2 | Databases: jobs, page and Overview. In use after a restore was tried |
| 3 | Screenshots: pull and pages |
| 4 | Old scripts and pages removed, links on the home page changed |

**Changing over**, for each kind: turn the old job off, turn the new one on, run it once, and compare. They never run at the same time. Going back is the same in
reverse. The old scripts stay on the server for two weeks.

Turning off the database job needs `sudo` on the server.

## Not included

- Aster's own nightly backup, which stays as it is. Its databases are backed up here as well.
- Restoring from the browser. The Databases page shows the commands.
- A copy on a second disk or machine. **Restore points and screenshots are on one disk**, and the images no longer exist at their source. This should be the next kind
  of backup.

## Decided

- A login was enough to see the screenshots. Since 1.3.0 it takes the role `historian`.
- The launchpad's section is `Backups`.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
| 2   | 2026-12-25 | Prototype on the server: no root job needed. Restore test instead of live copies. Open points decided |
| 3   | 2026-12-25 | As built: results for all kinds, `BackupKind`, address of an image |
| 4   | 2026-12-25 | Databases taken over |
| 5   | 2026-12-25 | Screenshots taken over |
| 6   | 2026-12-25 | Aster's own databases added |
| 7   | 2026-12-25 | Pages: tables in one centred column, all with the same compact style (`shared/summary.css`) |
| 8   | 2026-12-25 | Databases: one row for each run, which opens to show its databases. The last 14 runs and 6 restore tests |
| 9   | 2026-12-26 | A new database gets time for its first backup |
