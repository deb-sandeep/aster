# Feature list: core

> Format: see [Feature enhancements README](README.md)

| Feature | What it does |
|---------|--------------|
| [Server core](#server-core) | What every Aster server shares |
| [Client core](#client-core) | What every Aster SPA shares |
| [Deployment](#deployment) | How a release gets to the server and runs there |
| [Development data](#development-data) | Real data on a development machine |

## Server core

Errors, logging, the current user, database setup, settings, client data, jobs and the manifest check.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-24 | **Foundation.** `aster-parent`, the first `server-core` and the manifest schema. | [feature-design](2026-12-24/server-core-foundation/feature-design.md), [implementation-plan](2026-12-24/server-core-foundation/implementation-plan.md), [api-changes](2026-12-24/server-core-foundation/api-changes.md) |
| 2026-12-25 | **Exported tiles** in the manifest, and orderly shutdown. | [api-changes](2026-12-25/admin-pages/api-changes.md) |
| 2026-12-26 | **Alerts**, server core 1.3.0. An application reports a problem, and when it is over. | [api-changes](2026-12-26/alerts/api-changes.md) |
| 2026-12-26 | **Mails**, server core 1.4.0. An application sends a mail without knowing the mail server. | [api-changes](2026-12-26/mail-service/api-changes.md) |
| 2027-01-01 | **Lists that sort and filter**, server core 1.5.0. `ListConditions`, and the history of jobs. | [feature-design](2027-01-01/table-controls/feature-design.md), [api-changes](2027-01-01/table-controls/api-changes.md) |

## Client core

The application shell, components, API access, login state, client data, jobs page and styles.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-24 | **Foundation.** `lib-core` moved to the current Angular version, plus the shell. | [feature-design](2026-12-24/client-core-foundation/feature-design.md), [implementation-plan](2026-12-24/client-core-foundation/implementation-plan.md), [api-changes](2026-12-24/client-core-foundation/api-changes.md) |
| 2026-12-26 | **A bell in the header**, client core 1.5.0, with the unread alerts. | [api-changes](2026-12-26/alerts/api-changes.md) |
| 2027-01-01 | **Tables that sort and filter**, client core 1.6.0. Headers for every table, also on the jobs page. | [feature-design](2027-01-01/table-controls/feature-design.md), [api-changes](2027-01-01/table-controls/api-changes.md) |
| 2027-01-01 | **Dialogs as large as their content**, client core 1.7.0. | [api-changes](2027-01-01/dialog-size/api-changes.md) |
| 2027-01-01 | **Brighter pages and darker text**, client core 1.8.0. | [api-changes](2027-01-01/colours/api-changes.md) |

## Deployment

Scripts to build, deploy, roll back and control applications.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-24 | **First version.** Deploy scripts, `launchd` agents and database logins. | [feature-design](2026-12-24/deployment/feature-design.md), [implementation-plan](2026-12-24/deployment/implementation-plan.md) |
| 2026-12-25 | **Scripts for the development machine** moved from `core/scripts/` to `core/scripts/local/`. Older records give the old paths. | None. The scripts are described in Admin > Docs |

## Development data

Copies of the server's data, for development.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-25 | **Data refresh.** `aster-datarefresh` replaces the local schemas with the server's. | [feature-design](2026-12-25/data-refresh/feature-design.md) |
| 2027-01-01 | **WebSockets.** The stand-in for the gateway passes them on. | [feature-design](2027-01-01/dev-websockets/feature-design.md) |
