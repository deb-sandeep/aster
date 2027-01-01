# Tables that sort and filter

> Format: see [Feature enhancements README](../../README.md)

**Status:** released in client core 1.6.0 and server core 1.5.0

Column headers that sort and filter, for every application. They began in the [AI hub](../../../../../apps/ai-hub/docs/feature-enhancements/2027-01-01/table-controls/feature-design.md),
which describes their use.

## Decisions

- **Two kinds of lists.** `TableView` sorts and filters rows that are all in the browser. `SearchHead` only holds what was chosen, for lists that come in pages, and lets the page
  ask the server 300 ms after the last change.
- **The jobs page uses both.** Jobs are all in the browser, and runs come in pages. Its row of filters is gone, and both tables are as wide as their content.
- **"Delete all found" deletes what the page shows.** A filter that was just typed may not have been searched with yet. So the filter of the last answer counts, and not the one in the header.
- **`ListConditions` in server core** makes conditions and order with JPA. A text is found with `LOCATE` rather than `LIKE`, in which `_` and `%` would match anything.
  `ORDER BY` has a first part for empty values, since MySQL and MariaDB would put them first.
- **The duration of a run** is a formula and not a column, so there is no migration.

Meds Tracker had headers of its own before, with one text field for each column that also takes `<2`. It keeps them: changing them would change how its users work.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Initial version |
