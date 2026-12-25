# Backups: decisions to review

> Format: see [Feature enhancements README](../../README.md)

**Status:** waiting for review

Made while building and deploying version 1.0.0. Each can still be changed.

## On the server

| # | Decision | Why | To change it |
|---|---|---|---|
| 1 | The old jobs keep running, and nothing of theirs was changed | Turning them off is for the owner to decide | [Taking over](deploy-notes.md#taking-over) |
| 2 | Database backups go into a new restic repository of the application's own, not the existing one | Removing old restore points would otherwise work on real history before the application is trusted | Point the settings at the existing repository |
| 3 | They run at 03:00 instead of 02:00 for now | The old job runs at 02:00 | Remove the external schedule |
| 4 | Screenshots are only shown. Fetching is off, and so is deleting at the source | The old job files them, and two jobs must not | Two settings |
| 5 | The restore test has its own login, for schemas that begin with `aster_restore_test_` | Nothing it does can reach real data | |

## In the application

| # | Decision | Why |
|---|---|---|
| 6 | No live copies. The old job still refreshes them until it is turned off | Confirmed: nothing reads them |
| 7 | All jobs that need settings are inactive until the external configuration turns them on | A copy without settings must not do anything |
| 8 | Old restore points are removed only after a run in which every database succeeded | After a failure, they could be needed |
| 9 | The age of screenshots is that of the newest image, whoever fetched it | Also notices if the source stops making them |
| 10 | A pull that found nothing isn't in the list of runs, only in the job history | 24 lines a day would hide the interesting ones |
| 11 | Limits and retention are settings in the database, but have no page yet | Rarely changed. They can be set through the API |
| 12 | The pages show whole images also where they are small. No thumbnails are made | Simple. A month loads up to 31 images, only as they scroll into view |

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

**Not tried yet:** fetching screenshots with the application on the server. Its tests use a stand-in for SSH. When it is taken over, begin without deleting.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
| 2   | 2026-12-25 | Results of the first runs |
| 3   | 2026-12-25 | No live copies: confirmed |
