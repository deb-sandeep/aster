# Feature list: home-backup

> Format: see [Feature enhancements README](README.md)

| Feature | What it does |
|---------|--------------|
| [Backups](#backups) | Backs up databases and screenshots, and shows their state |
| [Screenshots: the journey](#screenshots-the-journey) | Shows the screenshots as films of the work done |

## Backups

Jobs that back up each kind of data, with a page for each.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-25 | **First version**, 1.0.0. Databases and screenshots. | [feature-design](2026-12-25/backups/feature-design.md), [decisions](2026-12-25/backups/decisions.md), [deploy-notes](2026-12-25/backups/deploy-notes.md) |
| 2026-12-25 | **Compact tables**, 1.0.1. Centred pages, and backups wait for a running restore test. | [feature-design](2026-12-25/backups/feature-design.md) |
| 2026-12-25 | **One row for each run**, 1.1.0. It opens to show its databases. | [feature-design](2026-12-25/backups/feature-design.md) |
| 2026-12-25 | **Only runs that matter**, 1.1.1. Runs disappear from the page together with their restore points. | [decisions](2026-12-25/backups/decisions.md) |
| 2026-12-26 | **Roles**, 1.3.0. `historian` sees only the screenshots, and `operator` the backups. | [decisions](2026-12-25/backups/decisions.md) |
| 2026-12-26 | **Quiet hours**, 1.3.1. No fetching of screenshots, and no false alarm, while the source makes none. | [decisions](2026-12-25/backups/decisions.md) |
| 2026-12-26 | **The bell for alerts** in the header, 1.3.2. Failed jobs are reported by the gateway. | [gateway](../../../../gateway/docs/feature-enhancements/2026-12-26/alerts/feature-design.md) |
| 2026-12-26 | **Time for the first backup** of a new database, 1.3.3. It is no longer reported before the next nightly run. | [feature-design](2026-12-25/backups/feature-design.md) |

## Screenshots: the journey

Films of all days, one day or one topic, with hours, streaks and milestones.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-25 | **First version**, 1.2.0. Replaces the pages of a month and a week. | [feature-design](2026-12-25/screenshot-journey/feature-design.md), [decisions](2026-12-25/screenshot-journey/decisions.md), [deploy-notes](2026-12-25/screenshot-journey/deploy-notes.md) |
| 2026-12-25 | **One screen**, 1.2.1. The film of the journey and the heatmap fit on the screen together. | [decisions](2026-12-25/screenshot-journey/decisions.md) |
| 2026-12-25 | **Only sessions in the films of topics**, 1.2.2. The dashboards between them are left out. | [decisions](2026-12-25/screenshot-journey/decisions.md) |
| 2026-12-25 | **Topics by subject**, 1.2.3. In three columns, with the hours of each subject. | [decisions](2026-12-25/screenshot-journey/decisions.md) |
| 2026-12-26 | **A calmer player**, 1.2.4. Its text no longer moves the page, and a paused film stays paused. | [decisions](2026-12-25/screenshot-journey/decisions.md) |

## Tables

Sorting and filtering in the column headers.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2027-01-01 | **First version**, 1.4.0, with client core 1.6.0. Also on the jobs page. A filter for remarks also searches those of the single results of a run. | [feature-design](../../../../core/docs/feature-enhancements/2027-01-01/table-controls/feature-design.md) of core |
| 2027-01-01 | **Brighter pages, darker text, and dialogs that fit their content**, 1.4.0, with client core 1.8.0. | [api-changes](../../../../core/docs/feature-enhancements/2027-01-01/colours/api-changes.md) of core |
