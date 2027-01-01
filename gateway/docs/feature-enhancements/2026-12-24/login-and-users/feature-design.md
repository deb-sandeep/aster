# Login, users and home network access: feature design

> Format: see [Feature enhancements README](../../README.md)

**Status:** approved

Step 4 of the build order in [design.md](../../../../../docs/design.md). See [api-changes.md](api-changes.md) for the API.

| In scope | Later |
|---|---|
| Login, logout, own password and sessions | Password reset by e-mail, login with other accounts |
| Admin pages for users, roles and sessions | Admin pages for applications (step 5) |
| Recording history | The page that shows it (step 5) |
| HTTPS through Caddy, open to the home network | Access from outside the home |
| An interim backup of Aster's own data | home-backup (iteration 2) |

## Users

| Field | Notes |
|---|---|
| Login name | Lowercase letters, digits, `.`, `-` and `_`. Unique. Can't be changed |
| Display name | Shown in the header |
| Password | 4 to 72 characters, without other rules. Until gateway 1.3.3, at least 10. Stored as a bcrypt hash |
| Gateway role | `USER` or `ADMIN`. An admin holds every role of every application |
| Enabled | A disabled user keeps everything but can't log in |
| Must change password | Set for a new user and after a reset |

- An admin creates users. The gateway makes up the first password and shows it **once**; the user has to choose another at the first login.
- Deleting asks for the login name again. IDs are never reused, so data that an application keeps for a deleted user never reaches someone else.
- The last enabled admin can't be deleted, disabled or demoted.
- Roles of an application that isn't deployed at the moment are kept, and shown as such.

### The first admin

`bin/aster-create-admin <login name>`, run on the server by its owner. It prints a one-time password. For an existing user it resets the password and
makes the user an enabled admin again, which is also the way back in if every admin password is lost.

## Sessions

- The browser gets a random 256-bit token in a cookie. The database keeps only its SHA-256, so a stolen dump can't be used to log in.
- The cookie is `HttpOnly`, `SameSite=Lax` and, on the server, `Secure` with the `__Host-` prefix. So other services on the same machine, on other ports,
  neither receive nor replace it.
- A session ends after 30 days without use, or 180 days in any case.
- Changing a password ends the user's other sessions. A reset, disabling and deleting end all of them.
- Users and roles are read on each request, through a small cache that every change empties. **So a change applies to the very next request.** The exception is
  a WebSocket or live stream that is already open: it lasts until the application or the browser closes it.
- With "must change password", every request counts as a guest's, except those needed to change it.

**Different from the platform design:** a table of our own instead of Spring Session. The gateway already asks one small interface who the user is, and needs
to list and end sessions per user. Spring Session would add its own tables, serialized Java objects and a second notion of a session.

## Protection

| Against | How |
|---|---|
| Guessing passwords | After 5 failures, each further attempt has to wait: 5 s, doubling to 15 min. Counted per login name and per device address, and forgotten after a success or an hour |
| Finding out login names | Same message and same effort for an unknown name, a wrong password and a disabled user |
| Other web sites acting for the user | `SameSite=Lax`, and every `POST`, `PUT` and `DELETE` with a session needs an `Origin` header naming Aster's own address |
| Being sent elsewhere after login | `returnTo` must be a path on this server |
| Being shown in another site's frame | `Content-Security-Policy: frame-ancestors 'self'` |

**Different from the platform design:** the `Origin` check replaces CSRF tokens. All current browsers send the header, it works for WebSockets as well, and an
application that calls its API without Angular needs nothing special.

This check alone decides about WebSockets. The gateway's library has one of its own, which compares `Origin` with the address that Caddy calls, and so refused
every page on HTTPS. It is switched off. For a WebSocket, `Origin` is therefore also checked without a session.

The device's address comes from Caddy's `X-Forwarded-For`, which Caddy sets itself and the gateway believes only on its loopback connection.

## Pages

- **`/login`** in the launchpad's SPA: login name, password, and the reason when a login fails, including the time to wait. Then on to `returnTo`.
- **`/account`**, behind the name in the header of every application: change the password, see and end own sessions (device, last use).
- **`/admin/`**, a new SPA `app-admin`, only for admins, with a tile in a section "Aster". Step 4 has one page, **Users**: a list with state, role and
  last login, and for each user the details, the roles per application as checkboxes, the sessions, and the buttons to reset, disable and delete.
  Step 5 adds pages to the same SPA.

The development login, where one chooses who to be, stays in the `dev` profile. `aster.gateway.dev-login=false` turns it off, to work on the real one.

## Data

```
app_user       id, login_name (unique), display_name, password_hash, gateway_role, enabled,
               must_change_password, created_at, last_login_at
app_user_role  user_id, app_id, role (unique together)
app_session    id, token_hash (unique), user_id, device, address, created_at, last_used_at
audit_log      id, at, user_id, login_name, action, target, result, detail
```

- `last_used_at` is written at most every 5 minutes.
- **History** covers logins and failed ones, logouts, ended sessions, and every change to a user or role. It keeps the login name as text, so entries survive the
  user. Never a password. Kept for a year.

## Code

| Package | Content |
|---|---|
| `service/user` | `UserService`, rules such as the last admin, password hashing |
| `service/session` | `DbSessionUsers` beside `DevSessionUsers`, throttling, the cache. `GuestsOnly` goes away |
| `service/audit` | `AuditService` |
| `dao/{user,session,audit}` | Entities and repositories |
| `endpoints/rest/{session,account,admin/user}` | APIs |
| `routing/OriginCheck` | Part of the filter that runs before everything else |

Only `spring-security-crypto` is added, for bcrypt. Not Spring Security as a whole: the access rules already come from the manifests.

## Home network access

```
browser ── https ──> Caddy :443 ──> gateway 127.0.0.1:9000
browser ── http ───> Caddy :80  ──> the existing home page, unchanged
```

### The change to Caddy

One option in the global part, one line for the certificate in the existing `:80` site, and one new site:

```
{
	admin off                          # as today
	auto_https disable_redirects       # new
	skip_install_trust                 # new
}

:80 {
	handle /aster-ca.crt { ... }       # new: the certificate to trust
	...                                # everything else as today
}

https://<server> {
	tls internal
	reverse_proxy 127.0.0.1:9000
}
```

- **`disable_redirects`** matters: without it, Caddy would send `http://<server>/` to HTTPS, and the existing home page and its status pages would disappear.
- **No HSTS header, ever.** It would make browsers use HTTPS for every port of the server, and break the services that run there on plain HTTP.
- Before the change, the new file is validated and tried on other ports with a second Caddy, and the old one is saved. Caddy's admin interface is
  off, so it has to restart, which interrupts the home page for about a second. Going back is copying the old file and restarting.

### The certificate

Caddy makes its own authority. Until a device trusts it, the browser shows a warning.

- Each device trusts it once: download `http://<server>/aster-ca.crt`, compare its fingerprint with the one that the server shows, and install it. `deploy-notes.md`
  will have the steps for Mac, iPhone, Android and Linux.
- Whoever has the authority's key could impersonate any site to these devices. The key never leaves the server, and is readable by the owner only.

## Interim backup

- `launchd` runs `bin/aster-backup` each night at 01:30. It saves every application's schema and configuration to `backups/nightly/`, and keeps 14.
- These are on the same disk. So `aster-deploy` also fetches the latest to the development machine, under `~/.aster/server-backups/`, readable by the owner only.
- The existing backup isn't changed. home-backup replaces all of this.

## Changes elsewhere

- `design.md`: sessions, the `Origin` check, HSTS, the tables above, and history from step 4.
- Client core 1.3.0: the name in the header links to `/account`.
- Core scripts: `aster-create-admin` and `aster-backup`.
- Sample application: none. That is part of the test.

## Rolling out

1. Interim backup.
2. Gateway 1.1.0, still only through the tunnel.
3. The owner creates the first admin, and logs in through the tunnel.
4. All security checks below, on the server.
5. Only then Caddy's new site.
6. Trust the certificate on one device of each kind.

## Done when

1. The first admin logs in, creates a user, and grants them `operator` in the sample application.
2. That user has to change the password, then uses Control. Without the role, the API answers 403.
3. Removing the role, disabling the user and ending the session each apply to the next request.
4. Every admin API answers 401 to a guest and 403 to a user.
5. The last admin can't be removed in any way, nor by two requests at the same time.
6. Repeated wrong passwords have to wait, and an unknown name can't be told from a wrong password.
7. A change with a foreign or missing `Origin` is refused, over HTTP and WebSocket.
8. Sessions survive a restart of the gateway.
9. No password or token is in a log, the history or the database.
10. From another device, `https://<server>/` works without a warning once trusted. Ports 9000 and 9101 still don't answer.
11. The existing home page, status pages and services work as before, at the same addresses.
12. A nightly backup can be restored into an empty schema, and a user can log in with it.

## Decisions made

1. A session lasts up to 30 days without use.
2. Caddy may be changed as described, as the last part of the rollout.
3. Devices at first: Mac, iPhone, Android, and the Linux servers of the owner's existing applications. The servers get instructions only: nothing is
   installed on them, and their programs don't log in. Access for programs would need tokens, which are planned for later.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | Approved |
| 3   | 2027-01-02 | WebSockets: only this check, also without a session. Gateway 1.5.4 |
