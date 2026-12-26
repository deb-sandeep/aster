# Backups: decisions to review

> Format: see [Feature enhancements README](../../README.md)

**Status:** waiting for review

Made while building and deploying version 1.0.0. Each can still be changed.

## On the server

| # | Decision | Why | To change it |
|---|---|---|---|
| 1 | The old jobs kept running at first. Both were turned off on 2026-12-25 | Turning them off is for the owner to decide | [Taking over](deploy-notes.md#taking-over) |
| 2 | Databases: a repository of its own at first. Since 2026-12-25, the existing one, with its history. The first one was deleted | Removing old restore points shouldn't work on real history before a first try | |
| 3 | They ran at 03:00 at first, and at 02:00 since the old job is off | Never two jobs at once | |
| 4 | Screenshots were only shown at first. Since 2026-12-25 they are fetched, but not deleted at the source | Deleting begins when the copies have been checked for a while | `delete-at-source` |
| 5 | The old pages, their status scripts and links were removed on 2026-12-25. The whole static site followed, and plain HTTP leads to Aster. The old addresses lead to the new pages | Everything is in the old project, and can be deployed from there again | |
| 5a | The restore test has its own login, for schemas that begin with `aster_restore_test_` | Nothing it does can reach real data | |
| 5b | Aster's own databases are backed up too, since 2026-12-25, with a login that can only read `aster_*` schemas | They get restore points, the restore test and a red tile. Aster's nightly backup stays, as it also saves the configuration | `servers.aster` in the external configuration |

## In the application

| # | Decision | Why |
|---|---|---|
| 6 | No live copies. They stay as they were on 2026-12-25 | Confirmed: nothing reads them |
| 7 | All jobs that need settings are inactive until the external configuration turns them on | A copy without settings must not do anything |
| 8 | Old restore points are removed only after a run in which every database succeeded | After a failure, they could be needed |
| 9 | The age of screenshots is that of the newest image, whoever fetched it | Also notices if the source stops making them |
| 10 | A pull that found nothing isn't in the list of runs, only in the job history | 24 lines a day would hide the interesting ones |
| 11 | Limits and retention are settings in the database, but have no page yet | Rarely changed. They can be set through the API |
| 12 | The pages show whole images also where they are small. No thumbnails are made | Simple. A month loads up to 31 images, only as they scroll into view |
| 13 | Each result has the start time of its run, and `/Result/{kind}/Run` groups by it. Older results got theirs from the job history | Times alone can't tell runs apart that follow each other closely |
| 14 | That column can be empty | The previous release can still write to the table after a rollback |
| 15 | The Databases page shows only runs of days that still have a restore point. Failed ones are shown for as long as daily restore points are kept | A run whose backup is gone is of no use. A failure must not disappear, though |
| 16 | The last 6 restore tests are shown, whatever happened to the restore points | They show that restoring works, not that one backup exists |
| 17 | Since 1.3.0, a login alone shows nothing. `operator` is for the backups and `historian` for the screenshots, and neither includes the other. Admins have both | A role that sees only the screenshots means that the rest needs a role too |
| 18 | Since 1.3.1, no screenshots are fetched during quiet hours, in which the source makes none. They don't count towards the age of the newest image either. The last images before them are fetched after them | Asked for. The check failed every night, although nothing was wrong. A longer limit would have noticed a real stop later |

## Room for changes to screenshots

- **`ScreenshotName`** alone knows how files are named, and **`ScreenshotArchive`** how they are stored.
- **`ScreenshotSource`** is an interface: images can come from elsewhere without a change to the rules for filing and deleting.
- **The API gives plain lists of times for each day.** Weeks, hours and calendars are made in the pages, so a new view needs no change to the server.
- **The pages are made of four parts** that don't know each other: `month-calendar`, `hour-table`, `image-grid` and `image-viewer`. The last two take any list of
  screenshots.

## Tried on the server

On 2026-12-25, after the deployment:

| Checked | Result |
|---|---|
| First run of `databases` | 95 seconds, 4 databases |
| `restore-test` | 27 seconds, 125 tables with 2.5 million rows, all as at the source |
| Screenshots | All 125,204 are listed |
| Without a login | Every API of the application answers 401 |

With Aster's three databases, 7 were backed up in 171 seconds, and all restored as at the source.

**Jobs at the same time:** removing old restore points failed while a restore test was reading the repository. Since version 1.0.1, restic waits
up to 10 minutes for the other one.

**Fetching screenshots** was tried when it was taken over: 6 images, all the same as at the source. **Not tried yet:** deleting at the real source.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
| 2   | 2026-12-25 | Results of the first runs |
| 3   | 2026-12-25 | No live copies: confirmed |
| 4   | 2026-12-25 | Databases taken over from the old job |
| 5   | 2026-12-25 | Screenshots taken over, without deleting |
| 6   | 2026-12-25 | Old pages removed |
| 7   | 2026-12-25 | Static site retired |
| 8   | 2026-12-25 | Aster's own databases added |
| 9   | 2026-12-25 | First repository deleted |
| 10  | 2026-12-25 | Restic waits for a lock |
| 11  | 2026-12-25 | Results know their run |
| 12  | 2026-12-25 | Only runs whose backups are still kept |
