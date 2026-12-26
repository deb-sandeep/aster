# Routing, registry and launchpad

> Format: see [Feature enhancements README](../../README.md)

**Status:** approved

Step 2 of the [platform design](../../../../../docs/design.md#14-build-order-and-acceptance): the sample application opens from a
launchpad, and the gateway enforces its `app.json`.

## Scope

| In this feature | Later |
|---|---|
| Finding applications, checking manifests | Start, stop, logs, history (step 5) |
| Routing APIs, WebSockets and SPA files | Users, passwords, stored sessions, HTTPS (step 4) |
| Enforcing the access rules | Granting roles (step 4) |
| Launchpad with health and job status | External links, hiding and ordering tiles (step 5) |
| Choosing who to be, in development only | Deploy scripts, `gateway/app.json` (step 3) |

The gateway has a schema, `aster_gateway`, because `server-core` needs one. It holds only core's tables for now.

**On a deployed server nobody can log in until step 4.** Everyone is a guest, so only open SPAs and APIs work. Nothing is
opened up temporarily to get around that.

## Finding applications

```
$ASTER_HOME/apps/<id>/current/
├── app.json
└── ui/<spa>/index.html
```

- Every 2 seconds the gateway looks at each `current` link and its manifest. It reads the manifest again only if one of them has changed.
- The whole registry is replaced in one step, so a request sees either the old or the new state.
- SPA files are read from the release that `current` pointed to at that time, not through the link.

| Problem | Result |
|---|---|
| Invalid `app.json` | The last valid version stays in force. After a gateway restart there is none, so the application is left out |
| `id` differs from the folder's name | Same |
| Port already used by another application, or by the gateway | The application that had it first keeps it. At startup, the first by ID |
| `current` is missing | The application is removed |
| An SPA in the manifest has no `index.html` | Same as an invalid manifest |

Each problem is logged once, when it appears, and again when it is solved. The admin pages show them in step 5. The folder
`gateway` is skipped.

## Handling a request

| Address | Handled by |
|---|---|
| `/api/gateway/**` | The gateway's own API |
| `/api/<id>/**` | The application's server |
| `/apps/<id>/<spa>/**` | The SPA's files |
| anything else | The gateway's own UI |

### Calls to an application

In this order:

1. **Refuse odd paths** with 400: `..` or `.` segments, `//`, `;`, a backslash, and encoded forms of these or of `/`.
2. Find the application, or answer 404. `/actuator/**` is 404 too.
3. Apply the access rules: 401 for a guest, 403 for a missing role.
4. Remove every `X-Aster-*` header the browser sent, and the gateway's own session cookie. Set the headers of the contract.
5. Forward, or answer 503 if the application doesn't accept the connection.

The first step matters most. The rules must judge exactly the path that the application will see. Otherwise `/Board/../Control/X` could match the open rule
for `/Board/**` and still reach `/Control/X`.

| Rule detail | Behaviour |
|---|---|
| Patterns | Spring's: `*` is one segment, and `**` is any number, including none |
| `HEAD` | Follows the rules for `GET` |
| WebSocket | The handshake is a `GET`, with the same checks. Only pages from the same address may connect |
| `ADMIN` | Passes every rule. Used from step 4 |

- Bodies are streamed in both directions, with no size limit in the gateway.
- Connecting may take 2 seconds. There is no limit on the response, since downloads and live streams can last for hours. Requests run on
  virtual threads, so waiting ones cost little.
- An error made by the application passes through unchanged. The gateway's own errors use the `AR` envelope.

### SPA files

- The SPA's `access` applies to its files. A guest is sent to `/login?returnTo=<address>`; a user without the role sees a plain "not allowed" page.
- `/apps/<id>/<spa>` redirects to the address with a final `/`.
- An unknown path gets `index.html`, so every page can be bookmarked. An unknown path that ends in a file extension is 404 instead: a missing
  script must not come back as HTML.
- Files with a hash in their name are cached for a year. Everything else is checked with the server each time.
- Only files inside the SPA's folder are served.

## Status

| Source | How often | Result |
|---|---|---|
| The application's `healthPath` | Every 10 seconds, 2 second limit | up or down |
| `$ASTER_HOME/status/<id>/*.json` | When the launchpad asks | failed, overdue or fine |

A job is overdue when its `next_scheduled` is more than 5 minutes ago and it isn't running. An unreadable status file counts as failed.
Routing doesn't depend on the health check: a request is always tried.

## Launchpad

```
┌ Aster > Home ─────────────────────────────── Asha ⎋ ┐
│ ▾ Platform                                           │
│   ┌─────────┐   ┌─────────┐                          │
│   │    ▤   ●│   │    ⚙   ●│   ● red: down, or a job  │
│   │  Board  │   │ Control │     failed or is overdue │
│   └─────────┘   └─────────┘                          │
└──────────────────────────────────────────────────────┘
```

- The look of SConsoleNxtUI's `app-home`: sections that fold, with coloured tiles. Tiles are real links, so they open in a new tab as usual and
  work from the keyboard.
- A section that was closed stays closed, on every device of the user. Kept as personal client data, by the names of the closed ones, so that a new
  section is open. For a guest, all are open again after a reload.
- One tile per SPA the user may open. A guest sees only open ones, and a "Log in" link.
- Only a problem is marked, with a red dot and a few words: "Down", "Job failed" or "Job overdue". All the SPAs of an application show the same status.
  Colour alone never carries the message.
- A tile that is down can still be opened.
- Sections and tiles are in alphabetical order until admins can arrange them in step 5.
- It refreshes every 30 seconds while the page is visible, and works on a phone.

## Who is using it, in development

With the `dev` profile, `/login` offers a guest, a user and an operator, as `dev-gateway.mjs` does now. The operator has every role of every
application. Without the profile this code isn't loaded, and `server-core` already refuses the profile on a deployed server. Step 4 puts the
real login in its place, behind the same interface.

`dev-gateway.mjs` stays, for working on one application without the gateway.

## Server

```
com.sandy.aster.gateway
├── GatewayServer, GatewayConfig
├── service/
│   ├── registry/       AppRegistry, AppScanner
│   ├── access/         AccessRules, PathCheck
│   ├── session/        SessionUsers, DevSessionUsers
│   └── status/         HealthChecker, JobStatusReader
├── routing/            ApiRoute, SpaFiles, GatewayHeadersFilter
└── endpoints/rest/
    ├── session/        SessionAPIs
    └── launchpad/      LaunchpadAPIs, vo/
```

`routing` is an extra package beside the usual three. It is on the same level as `endpoints`, and also only uses `service`.

Port 9000, or 9100 in the `dev` profile, on `127.0.0.1` only. One external setting besides the database: `aster.home`, as in every server.

## UI

```
gateway-ui/projects/
└── app-home/src/features/launchpad/     served at /
```

Login and admin pages follow in steps 4 and 5.

## Changes elsewhere

| Where | Change |
|---|---|
| Client core 1.2.0 | An application without a menu gets no empty menubar |
| Sample application | Pastel tile colours, as in `app-home`, since the text on them is black |
| `core/scripts/aster-dev-link <id>` | New. Links an application's `app.json` and built UI into `~/.aster/home/apps/`, so that a local gateway finds it |
| Platform design | Section 2: WebSocket proxying is confirmed. Section 4: which paths are refused. Section 5.1: what happens to an invalid manifest after a restart. Section 9: gateway tables arrive with the steps that need them |

## Tried before writing this

A throwaway gateway, with the versions pinned in `aster-parent`:

| Question | Result |
|---|---|
| Can the target of a route change while running? | Yes, on the next request |
| WebSockets | Work through the same route. A foreign origin is refused, and forged headers are replaced |
| Live streams | Each event arrives as it is sent |
| Large transfers | 300 MB up, as a plain body and as a form, and 300 MB down, with a 128 MB heap |
| Odd paths | `/Board/../Control/X` and `/Board;v=1/X` were forwarded as they are. Hence step 1 above |
| HTTP/2 | The gateway's client tries to upgrade each connection to it. It is fixed to HTTP/1.1 |

A single WebSocket message can be 64 KB by default. It is a setting, to be raised when an application needs it.

## Done when

1. The launchpad opens both sample SPAs, and reloading a page inside them works.
2. As guest, user and operator, every rule in the sample's `app.json` gives the expected answer.
3. Forged `X-Aster-*` headers and every kind of odd path are refused or have no effect.
4. Switching `current` to another release shows on the next page load, without a gateway restart.
5. A broken `app.json` leaves the running version in use, and one application's error doesn't affect another.
6. Stopping the sample server turns its tiles red within 15 seconds, and calls answer 503. Starting it again clears both.
7. A failed `tidy` run turns the tiles red.
8. WebSocket, live stream and 300 MB upload work through the gateway, as automated tests.
9. The launchpad works at phone width.
10. The gateway's memory use is recorded.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | Approved |
| 3   | 2026-12-24 | Another port for development |
