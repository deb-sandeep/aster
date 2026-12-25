# Data refresh

> Format: see [Feature enhancements README](../../README.md)

**Status:** built

`core/scripts/aster-datarefresh` replaces the schemas on a development machine with a fresh copy of the server's, to develop and test with real data.
Without arguments it copies every application that has a configuration on the server, and the gateway. With IDs, only those.

## Rules

- **It only reads from the server.** The dump is made there through SSH, by the same function as the nightly backup, so the database needn't be reachable
  from the network and its password stays on the server.
- **All dumps are fetched and checked first.** One that is incomplete stops the refresh before anything local changes.
- **It refuses while a local application to be refreshed is running**, judged by its port in the `dev` profile.
- **A schema is dropped and created again**, not loaded over. Tables of a newer, local migration would otherwise stay behind, and the migration would fail
  when it runs again.
- **The old local data is saved first**, and put back if the load fails. The last 5 refreshes stay in `~/.aster/data-refresh/`.
- **It uses the login of `aster-create-dev-db-user`**, which can only touch `aster_*` schemas.

## From MariaDB to MySQL

| In a dump of MariaDB | In the copy |
|---|---|
| A first line that turns on its sandbox mode | Removed: MySQL's client refuses it |
| Collation `utf8mb4_uca1400_ai_ci`, its default | `utf8mb4_unicode_ci`. Aster's own tables always name theirs, so this is a precaution |

## Good to know

- The copy includes users, password hashes, sessions, history and job settings. The files are readable only by you.
- With real users in the local gateway, `--aster.gateway.dev-login=false` works with the server's logins.
- Only the database is copied, not files that applications keep in `data/`.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
