# Sorting and filtering tables

> Format: see [Feature enhancements README](../../README.md)

**Status:** built, in ai-hub 1.1.0

Every table on the hub's own pages can be sorted and filtered in its column headers. That includes the attempts of a job and the dialog with versions. The tables in the
manual are text, and are left out.

## Use

- **A click on the name** sorts ascending, then descending, then not at all. Empty values come last in both directions.
- **The funnel** opens the filter of the column, and is filled while that is active. Filters of several columns add up.
- Neither is stored: leaving the page resets both.

| Kind of column | Filter |
|---|---|
| `text` | Contains what was typed, in any case |
| `choice` | One or more of the values that occur |
| `number` | From, to, in the unit of the column |
| `date` | First and last day, both included, in the browser's time zone |

## Structure

- **`TableView`:** a page describes its columns once, and makes a `TableView` of its rows. The template shows `table.rows()`.
- **`ColumnHeaderComponent`:** `<th column="name" label="Name" [table]="table"></th>`. The filter is a native popover, so neither a table that scrolls
  nor a dialog cuts it off.
- **Live:** models are sorted within their gateway. A gateway without a match is hidden.
- **Audit:** the browser has only the first 100 jobs, so the server sorts and filters. `TableHead` holds what was chosen, and `AuditStore` asks for it. This replaces the
  filters above the list. Tier and reference became columns.

- **Gateways and models:** the gateway and the aliases of a model are columns of their own.
- **Adding an entry:** a plus next to the heading, in place of a button below the table. This also applies to the applications, and to the roots, models and keys of each.

It started in ai-hub, and is part of [client core 1.6.0](../../../../../../core/docs/feature-enhancements/2027-01-01/table-controls/feature-design.md) since rev 2.

## API

`GET /Audit/Job`, which only the hub's pages use:

| Parameter | Change |
|---|---|
| `app`, `state`, `tier` | Take several values, separated by commas. The state `CACHED` stands for an answer from the cache, which `DONE` no longer includes |
| `root`, `purpose`, `ref`, `model` | Find a part of the text, no longer only all of it |
| `minId`, `maxId`, `minAttempts`, `maxAttempts`, `minTook`, `maxTook` | New. Both ends are included, and the last two are milliseconds |
| `sort`, `descending` | New. One of the columns, such as `TOOK`. Without it, the newest come first |
| `offset` | New, in place of `before`, which works only for the newest first |

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Initial version |
| 2 | 2027-01-01 | Moved to client core, which also brings it to the page Jobs |
