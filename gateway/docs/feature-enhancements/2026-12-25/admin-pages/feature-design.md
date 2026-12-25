# Admin pages and launchpad management

> Format: see [Feature enhancements README](../../README.md)

**Status:** built, in gateway 1.2.0

Step 5 of the [platform design](../../../../../docs/design.md), and the last large part of the gateway in iteration 1. An admin controls the applications,
reads their logs, sees the history and arranges the launchpad, all from the browser.

## Scope

| In | Later |
|---|---|
| Start, stop and restart, with state, health, version, uptime, memory and last exit | Controlling services outside Aster |
| View, follow, search, download and clean logs | Collecting logs of several applications in one view |
| History page | Notifications by mail or phone |
| Tiles exported by applications, and groups | Icons for each user, or an order of their own |
| Order and visibility of tiles, external links | Replacing the existing home page |

## Pages

All in the SPA `app-admin`, for admins only. Its menu gets three entries beside **Users**:

| Page | Content |
|---|---|
| **Applications** | One row each: state, version, uptime, memory, jobs with a problem, and the buttons. The gateway is the first row. Refreshed every 5 seconds |
| **Application** | The same in detail, the last exit and its reason, each job with its last and next run, and the log viewer |
| **Launchpad** | The launchpad's sections as a list, with buttons for up, down and hide, and the external links |
| **History** | Newest first, 50 per page, filtered by user, action, application or user concerned, result and dates |

Up and down buttons rather than dragging: they work on a phone and with a keyboard.

Tables are as wide as their content, not as the page, so that a row is easy to follow on a wide screen.
From 1100 pixels, there is more space between the columns.

In the history, a green tick is OK and a red cross is failed. Refused stays a word, since it isn't a fault of Aster.

## Controlling applications

### launchd is the only record

`launchd` already knows whether an application should run, and keeps that over a reboot. The gateway asks it and stores nothing of its own, so the pages and
`aster-ctl` can't disagree. **Different from the platform design:** the column `desired_state` isn't needed.

| Action | What the gateway runs |
|---|---|
| Stop | `launchctl disable`, then `bootout` |
| Start | `launchctl enable`, then `bootstrap` |
| Restart | `launchctl kickstart -k` |
| State | `launchctl print`, which takes about 10 ms, and `ps` for memory and uptime |

- The browser sends an ID and an action. The gateway looks the ID up among the deployed applications and runs one fixed command with separate arguments, never
  through a shell.
- An action answers at once, and the row then shows "Starting" or "Stopping" until it is done.
- One action at a time for each application, and none while a deployment of it is running (the folder `activating`): 409.
- Stop and restart ask for confirmation, and name a job that is running at the moment.

### The gateway itself

It can be restarted, not stopped. It answers first and restarts half a second later. The page waits until it is back, and the user stays logged in.

### States

| State | How it is recognised |
|---|---|
| Stopped | Disabled, and not loaded |
| Stopping | A stop or restart from these pages is under way |
| Starting | Has a process younger than 60 seconds that isn't healthy yet |
| Running | Healthy |
| Unhealthy | Has an older process, and three health checks in a row have failed |
| Crashing | Three unexpected exits within 10 minutes |
| Down | Should run, but has no process |
| Invalid | The manifest of the current release was refused. The reason is shown |

Applications that are only static pages have no state and no buttons.

### Noticing a crash

`launchd` counts how often it has started an application, and begins again at 1 after a deliberate stop. If the count has grown and the gateway didn't restart the
application itself, the process ended unexpectedly. `launchd` also says how: an exit code or a signal. This goes into the history.

A crash while the gateway itself is down isn't recorded. The application still comes back, since that is `launchd`'s work.

### More time to stop

**A problem in what is deployed now:** `launchd` kills an application 5 seconds after asking it to stop, as measured. A job that takes longer is cut off in the
middle. That matters for home-backup.

- The agents get `ExitTimeOut` 30.
- Core lets running requests and jobs finish for up to 20 seconds, and records a job that was cut off as failed.
- A job that can take longer must be able to start again after being cut off. This becomes a rule in the platform design.

## Logs

| File | Content |
|---|---|
| `app.log` | The current log |
| `app.log.<date>.<n>.gz` | Older ones, unpacked while reading |
| `launchd.log` | What the process prints before its log works. Useful if it doesn't start |

- **Viewing** starts at the end and loads earlier parts on request, never the whole file at once. Lines of a stack trace belong to the entry above them, also when
  filtering by level.
- **Following** asks every second for what was added since the last position. No WebSocket: it is simpler, and goes on by itself after the gateway or the network was away.
- **Searching** runs on the server, over one file or all files of the application, and stops at 500 entries. The text is plain, not a pattern.
- **A request ID** in the history or an error message can be searched here.
- **Downloading** gives one file, unpacked.
- **Cleaning** empties the two current files and deletes the older ones, after confirmation. It can't be undone.

A file is found by comparing its name with the application's actual files. A name from the browser never becomes part of a path.

## Tiles from applications

As agreed in section 4 of the platform design:

```json
"tiles": [
  { "spa": "control", "path": "/jobs", "name": "Jobs", "icon": "clock-history", "color": "#fde9c7", "access": "role:operator" }
]
```

- Every SPA has a tile of its own unless it says `"tile": false`. `tiles` adds more.
- An application whose manifest gives **more than one tile** becomes a group with its name as the heading and one marker for problems. It stays a group for a user who may see
  only one of the tiles, or if tiles are hidden. An application with one tile stays a plain tile.
- `access` can only narrow the access of the SPA.

The marker gets two calmer values beside the red ones: "Stopped" and "Starting", in grey. An application that an admin has stopped isn't a fault.

## Arranging the launchpad

- Sections, the entries of a section (groups, tiles and links) and the tiles of a group can each be moved up and down.
- Groups, tiles and links can be hidden. **Hiding isn't protection:** the address still works for whoever may open it.
- Something new appears at the end, by name. What an application no longer exports loses its settings after 90 days, so a rollback doesn't lose them.

### External links

| Field | Notes |
|---|---|
| Section, name, icon, colour | As for tiles. A section can be an existing one |
| Address | `http`, `https`, `smb` or `vnc`. Anything else is refused, since a link could otherwise run a script |
| Who sees it | Everybody, logged-in users, or admins |
| Health address | Optional. Asked every minute from the server. Any answer below 500 counts as up |

Links open in a new tab.

## History

| Recorded by | Entries |
|---|---|
| Already since step 4 | Logins, logouts, sessions, users, roles |
| Actions | Start, stop, restart, cleaned logs, changes to the launchpad and links |
| The gateway itself | Unexpected exits with their reason, unhealthy and healthy again, a new version of an application, a refused manifest, the gateway's own start |

Entries can't be changed or deleted here. They are kept for a year.

## Data

Migration `V2`:

```
launchpad_setting  id, item_key (unique), hidden, sort_order, last_seen_at
external_link      id, section, name, icon, color, url, access, health_url
```

`item_key` is `section:<name>`, `app:<id>`, `tile:<id>/<spa><path>` or `link:<id>`. This replaces `app_state` in the platform design.

## Code

| Package | Content |
|---|---|
| `service/control` | `AppControl` with `LaunchdControl`, and one for development that only reads health; states, crash detection |
| `service/log` | Listing, reading, searching and cleaning |
| `service/launchpad` | Groups, order, links |
| `endpoints/rest/admin/{app,launchpad,audit}` | APIs |

On the development machine applications are started from the IDE, so there the buttons are disabled with a note. `LaunchdControl` has tests of its own that
run on macOS with a throwaway agent.

## Tested beforehand

With throwaway agents on macOS 27: a process under `launchd` can stop, start and restart another agent and restart itself; a disabled agent refuses to start until
enabled; the count of starts rises after a crash and begins again after a stop; `launchctl print` tells the signal or exit code; and a process that takes longer
than its `ExitTimeOut` is killed.

## Changes elsewhere

- **Contract and server core 1.2.0:** `tiles` and `spas[].tile`, orderly shutdown. See the [core record](../../../../../core/docs/feature-enhancements/2026-12-25/admin-pages/api-changes.md).
- **Scripts:** `ExitTimeOut`, and more patience in `aster-ctl` and `aster-activate`.
- **Sample application 1.2.0:** exports a "Jobs" tile, a slow job, and the buttons "Crash" and "Become unhealthy" from step 6, since the tests here need them.
- **Platform design:** sections 4, 5.2, 5.4, 9 and 11.

Rollout: gateway 1.2.0 first, since it refuses fields it doesn't know, then the sample application.

## Done when

1. Stop, start and restart work for the sample application, and agree with `aster-ctl status`.
2. A stopped application stays stopped after a restart of the gateway, and its tiles say "Stopped".
3. "Crash" appears in the history with its reason, without anybody doing anything, and the application is back.
4. After repeated crashes the state is "Crashing".
5. "Become unhealthy" leads to "Unhealthy", and a restart cures it.
6. The gateway restarts itself, and the page and the login continue.
7. A job of 15 seconds finishes when its application is stopped. A longer one is recorded as failed.
8. A log can be followed while it grows, across the change to a new file, and a file of 100 MB opens in under a second.
9. Cleaning leaves an application that goes on logging into the emptied file.
10. No name or ID from the browser reaches a file or a command outside the application. Every new API answers 401 to a guest and 403 to a user.
11. The sample application is a group of three tiles, and an operator's tile isn't shown to others.
12. Order, hidden tiles and links survive a restart and a new release.
13. A link with a `javascript:` address is refused.

## Decisions made

1. The first links are the services and pages on the existing home page, and the owner's three existing applications. They are entered on the server, since
   addresses don't belong in the repository.
2. Guests see them. The services have logins of their own. The two pages about backups and screenshots stay public until they become applications.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
| 2   | 2026-12-25 | Approved |
| 3   | 2026-12-25 | Tables as wide as their content |
| 4   | 2026-12-25 | Thinner buttons, more space between columns, and ticks and crosses in the history |
