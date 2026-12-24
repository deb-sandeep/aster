# Login and users: implementation plan

**Status:** in progress

Each layer is tested, committed and pushed before the next one. Server tests run on MySQL and on the server's MariaDB.

| # | Layer | Main parts | Status |
|---|-------|------------|--------|
| 1 | Gateway server | Tables, users, sessions, throttling, `Origin` check, history, APIs, create-admin command | Done |
| 2 | Client core 1.3.0, 1.3.1 | Name in the header leads to `/account`; `mustChangePassword` | Done |
| 3 | Gateway UI | `/login` and `/account` in `app-home`; new `app-admin` with the Users page | Done |
| 4 | Scripts | `aster-create-admin`, `aster-backup`, copy of the latest backup at each deployment | Done |
| 5 | Records | `docs/design.md`, feature list, certificate steps in `deploy-notes.md` | Done |
| 6 | Rollout | Backup, gateway 1.1.0, first admin, security checks, Caddy, certificates | |

## Choices made while building

- **One change to users at a time.** The gateway is a single process, so a lock around each change is enough to keep two admins from removing each other.
- **Sessions are cached.** Every change to a user, role or session empties the cache, and a session read before a change is never cached after it. An entry lasts a minute at most, since `aster-create-admin` changes users from another process.
- **A failed attempt is counted before the password is checked**, so many guesses at the same moment don't slip through. Success clears the count.
- **An unknown login name isn't written to the history**, since people sometimes type their password there.
- **The hashing cost is a setting** (`aster.gateway.password-cost`, 11). Only tests lower it, and one test checks the real value.
