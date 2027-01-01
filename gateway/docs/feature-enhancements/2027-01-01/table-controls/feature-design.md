# Sorting and filtering in the admin pages

> Format: see [Feature enhancements README](../../README.md)

**Status:** built, in gateway 1.5.3

The tables of applications, jobs, users, mails, mail keys and history sort and filter in their column headers, with [client core 1.6.0](../../../../../core/docs/feature-enhancements/2027-01-01/table-controls/feature-design.md).

- **Mails and history** come in pages, so the server sorts and filters. The rows of filter fields above them are gone.
- **The time of a mail** in the filter and the order is the one that the list shows: when it was sent, or else when it was queued. Before, the filter took only the latter.
- **Keys** have a column for when they were revoked.

## API

Only the admin pages use these.

| Address | Parameter | Change |
|---|---|---|
| `GET /Admin/Mail` | `sender`, `state` | Take several values |
| | `minBytes`, `maxBytes` | New |
| | `sort`, `descending` | New. `TIME`, `SENDER`, `SUBJECT`, `SIZE` or `STATE` |
| `GET /Admin/Audit` | `action`, `result` | Take several values |
| | `user` | Part of the login name, no longer only all of it |
| | `detail` | New. Part of the details |
| | `sort`, `descending` | New. `TIME`, `USER`, `ACTION`, `TARGET`, `RESULT` or `DETAIL` |

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Initial version |
