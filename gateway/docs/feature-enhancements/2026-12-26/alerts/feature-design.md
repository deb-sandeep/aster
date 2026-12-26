# Alerts: feature design

> Format: see [Feature enhancements README](../../README.md)

**Status:** implemented, not deployed

One place for everything that needs attention. Applications report, and the gateway shows, remembers and mails. See [api-changes.md](api-changes.md)
for the API, and the [record in core](../../../../../core/docs/feature-enhancements/2026-12-26/alerts/api-changes.md) for what applications use.

| In scope | Later, or not at all |
|---|---|
| Alerts of applications, and of jobs and servers without their help | Alerts for external links |
| A bell in the header of every page, and a page to browse them | Notifications by the browser |
| Mails: errors at once, warnings in a daily summary | WhatsApp, which needs a business account and approved templates |

## An alert

One alert is **one problem, from its beginning to its end**. A job that fails every hour is one alert with a count, not 24 a day.

| Field | Notes |
|---|---|
| Application and key | Name the problem. The same key again, while it lasts, adds an occurrence |
| Severity | `INFO`, `WARNING`, `ERROR` or `CRITICAL` |
| Title | One line, up to 200 characters. It is also mailed |
| Detail | Plain text, only on the page |
| Link | A page of the application that helps |
| Role | Those who have it in the application see the alert too. Without one, only admins do |
| Resolved | When it was over. If it comes back after that, it is a new alert |

- If a problem gets worse, it is unread again, and is mailed again.
- Alerts are deleted 90 days after they were last reported, unless somebody has pinned them.

## Where they come from

| Source | Severity | Begins | Ends |
|---|---|---|---|
| An application | Its choice | It says so | It says so, or never |
| A job failed | `ERROR` | The job's status file says so | The next run succeeds |
| A job is overdue | `WARNING` | As on the launchpad | It runs |
| A server is down | `CRITICAL` | It hasn't answered 24 checks in a row, about 2 minutes. Not if an admin stopped it | It answers |

**The last three need nothing from applications.** The gateway already reads their job status files and checks their health, so they work with every release that
is deployed now.

**Applications leave files.** Each event is a file in `$ASTER_HOME/alerts/<id>/`, written aside and renamed. Every 5 seconds the gateway takes them in, in the
order of their names, and deletes each after it is saved.

| Considered | Why not |
|---|---|
| A call to the gateway | An alert would be lost while the gateway is down. It would also need a way for servers to prove who they are |
| The gateway reads the application's tables | Applications never read each other's schemas |

- A file that isn't valid is renamed to `.bad` and logged, so it doesn't hold up the others.
- If the database is down, the files wait.
- Taking in the same file twice changes nothing, since an occurrence must be later than the last one.

## Showing them

- **The bell** is part of client core's header. It shows the unread count, in red if one of them is an error or worse and still lasts. It asks every 30
  seconds while the page is visible. Guests don't have it, nor do pages behind a gateway that doesn't know alerts.
- **The page** is `/alerts` in `app-home`, for every user. Pinned alerts come first, then the latest. It filters by application, severity, and open, unread or
  pinned.
- Opening an alert marks it as read. It can be marked as unread again.
- **Read and pinned belong to each user.** One user's reading doesn't hide an alert from another.

## Mails

| Severity | Mail |
|---|---|
| `ERROR`, `CRITICAL` | Within about 15 seconds. Several at the same time share one |
| `WARNING` | One summary a day, at 08:00. None if there is nothing new |
| `INFO` | None |

- They are off until `aster.gateway.mail.to` and `spring.mail.host` are set in the external configuration.
- **A mail leaves the house**, so it has titles, times and a link, but no details.
- A problem that comes and goes is mailed once an hour at most.
- If the mail server can't be reached, the gateway tries again after 5 minutes. Alerts that began more than 3 days ago are no longer mailed.
- The mail server isn't part of the gateway's health: Aster doesn't restart because a mail server is down.

**If the server itself or the internet is down, nothing is mailed.** Noticing that takes something outside the house.

## Tables

| Table | Main columns |
|---|---|
| `alert` | `id`, `app_id`, `platform`, `alert_key`, `severity`, `title`, `detail`, `link`, `role`, `raised_at`, `last_at`, `occurrences`, `resolved_at`, `mailed_at` |
| `alert_user` | `alert_id`, `user_id` (unique together), `read_at`, `pinned` |

`platform` says that the gateway noticed the problem. So its keys, such as `job/tidy`, never meet those of an application.

## Code

| Part | Content |
|---|---|
| `service/alert/AlertService` | Begins, counts, ends, searches and cleans up |
| `service/alert/AlertInbox` | Takes in the files |
| `service/alert/AlertWatcher` | Jobs and servers. Compares what lasts now with what is open |
| `service/alert/AlertMailer` | Mails |
| `app-home`, `features/alerts` | The page |

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2026-12-26 | Initial version |
