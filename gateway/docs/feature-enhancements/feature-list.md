# Feature list: gateway

> Format: see [Feature enhancements README](README.md)

| Feature | What it does |
|---------|--------------|
| [Routing and launchpad](#routing-and-launchpad) | One address and one home page for every application |
| [Login and users](#login-and-users) | One login for every application, managed by admins |
| [Admin pages](#admin-pages) | Applications, logs, history and the launchpad, managed from the browser |
| [Alerts](#alerts) | What needs attention, on one page and by mail |
| [Mail service](#mail-service) | Sends and keeps the mails of applications and other systems |
| [UI structure](#ui-structure) | How the code of the UI is arranged |

## Routing and launchpad

Finds applications, checks access, forwards requests, serves SPAs and shows them as tiles.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-24 | **First version.** Registry, routing, access rules, status and launchpad. | [feature-design](2026-12-24/routing-and-launchpad/feature-design.md), [implementation-plan](2026-12-24/routing-and-launchpad/implementation-plan.md), [api-changes](2026-12-24/routing-and-launchpad/api-changes.md) |
| 2026-12-25 | **Groups of links, and a denser page.** Links can form groups. Sections in two columns, with smaller tiles. | [feature-design](2026-12-25/link-groups/feature-design.md), [api-changes](2026-12-25/link-groups/api-changes.md) |
| 2026-12-25 | **Tiles for the pages of Aster itself**, instead of one Admin tile. | [feature-design](2026-12-25/platform-tiles/feature-design.md) |
| 2026-12-26 | **Closed sections stay closed**, gateway 1.3.3. Remembered for each user, on every device. | [feature-design](2026-12-24/routing-and-launchpad/feature-design.md) |
| 2027-01-02 | **WebSockets of pages on HTTPS**, gateway 1.5.4. They were refused, so the Live page of the AI hub never connected on the server. | [feature-design](2026-12-24/login-and-users/feature-design.md) |
| 2027-01-01 | **How a request came**, gateway 1.5.1. Applications get the address and scheme from Caddy. | [feature-design](2027-01-01/forwarded-headers/feature-design.md) |
| 2027-01-01 | **Aster Services**, gateway 1.5.2. A section for what serves other applications: Mail, moved from "Aster Platform", and the AI hub. | [feature-design](2026-12-25/platform-tiles/feature-design.md) |
| 2027-01-02 | **Uploads reach applications**, gateway 1.5.5. The gateway read forms with files itself, so an application got an empty request, and more than 1 MB was refused. | None |

## Login and users

Login, sessions, users, roles and history, and access from the home network.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-24 | **First version.** | [feature-design](2026-12-24/login-and-users/feature-design.md), [implementation-plan](2026-12-24/login-and-users/implementation-plan.md), [api-changes](2026-12-24/login-and-users/api-changes.md), [deploy-notes](2026-12-24/login-and-users/deploy-notes.md) |
| 2026-12-26 | **Shorter passwords**, gateway 1.3.3. At least 4 characters instead of 10. | [feature-design](2026-12-24/login-and-users/feature-design.md) |

## Admin pages

Control of applications, logs, history, tiles and external links.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-25 | **First version.** | [feature-design](2026-12-25/admin-pages/feature-design.md), [implementation-plan](2026-12-25/admin-pages/implementation-plan.md), [api-changes](2026-12-25/admin-pages/api-changes.md) |
| 2026-12-25 | **Docs.** Aster's scripts and architecture as a tree of pages, with a search. | [feature-design](2026-12-25/admin-docs/feature-design.md) |
| 2027-01-01 | **Docs: moving around**, gateway 1.5.3. Back and Forward in the toolbar, Previous and Next at the end of each page. Compact tables. | [feature-design](2026-12-25/admin-docs/feature-design.md) |
| 2027-01-01 | **Sorting and filtering** in the column headers of all tables, gateway 1.5.3. | [feature-design](2027-01-01/table-controls/feature-design.md) |
| 2027-01-01 | **Brighter pages, darker text, and dialogs that fit their content**, gateway 1.5.3, with client core 1.8.0. | [api-changes](../../../core/docs/feature-enhancements/2027-01-01/colours/api-changes.md) of core |

## Alerts

Problems of applications, jobs and servers, with a bell in the header, a page, and mails.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-26 | **First version**, gateway 1.4.0. | [feature-design](2026-12-26/alerts/feature-design.md), [api-changes](2026-12-26/alerts/api-changes.md) |

## Mail service

Mails with HTML and attachments, their settings, and a record of all that were sent.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-26 | **First version**, gateway 1.5.0. | [feature-design](2026-12-26/mail-service/feature-design.md), [api-changes](2026-12-26/mail-service/api-changes.md), [deploy-notes](2026-12-26/mail-service/deploy-notes.md) |

## UI structure

Folders of the SPAs, their features and pages.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2026-12-25 | **Folders that follow the layout.** `sp-apps/`, and folders by kind in each feature. | [feature-design](2026-12-25/ui-folders/feature-design.md) |
