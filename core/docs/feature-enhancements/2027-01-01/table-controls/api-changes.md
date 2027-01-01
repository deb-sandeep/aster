# Tables that sort and filter: client core 1.6.0 and server core 1.5.0

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** released

How to use them is in Admin > Docs, in the Application-Aster Contract.

## Client core

| New | Purpose |
|---|---|
| `TableView` | Sorts and filters rows that are in the browser |
| `SearchHead` | The same choices for a list that the server searches |
| `TableHead` | What both have in common |
| `ColumnHeaderComponent` | `<th column="name" label="Name" [table]="table">` |
| `textColumn`, `choiceColumn`, `numberColumn`, `dateColumn` | Describe a column |
| `numberOf`, `startOf` | Turn what was entered into a number or a time, for a request |

The jobs page needs server core 1.5.0 to sort runs and to filter them by duration, starter and remarks, or by several results.

## Server core

| New | Purpose |
|---|---|
| `ListConditions` | Conditions and order of a list, for a JPA `Specification` |

`GET /Job/Run`. The filters, not the order, also apply to `DELETE /Job/Run`:

| Parameter | Change |
|---|---|
| `result` | Takes several values |
| `startedBy`, `remarks` | New. Part of the text. A scheduled run was started by `Schedule` |
| `minMillis`, `maxMillis` | New. Duration, both ends included. A run in progress has none |
| `sort`, `descending` | New. `RESULT`, `STARTED`, `JOB`, `DURATION`, `STARTED_BY` or `REMARKS`. Without it, the newest come first |

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Initial version |
