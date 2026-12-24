# Deployment: feature design

> Format: see [Feature enhancements README](../../README.md)

**Status:** approved

Step 3 of the build order in [design.md](../../../../../docs/design.md): scripts that build, deploy, roll back and control applications, and the first
deployment of the gateway and the sample application.

| In scope | Later |
|---|---|
| Build, deploy, rollback and control scripts | Controlling applications from the browser (step 5) |
| `launchd` agents | Crash history (step 5) |
| Database logins on the server, tests on MariaDB | |
| Access from a development machine through SSH | Access from the home network, HTTPS and login (step 4) |
| A dump of an application's schema before each deployment | Regular backups, by home-backup |
| Finding out whether a background server can reach other machines | |

## Principles

- **Nothing already on the server changes.** No existing service, web server setting, database, login or port is touched. Aster adds one folder, its own
  `launchd` agents, and its own schemas and logins.
- **The development machine builds, the server only runs.** The server needs Java and a database client, not Maven, Node or the repository.
- **A deployment that fails leaves the previous release running.**
- **No password passes through a deploy script.**

## A release

```
releases/<version>/
├── app.json              for the gateway: release.json
├── build.json            commit, build time, checksum of the jar
├── server/app.jar
└── ui/<spa>/
```

- The version is the one in `app.json`. A version that is already on the server is refused, so each deployment needs a new one.
- The gateway has no `app.json`, since it isn't an application. `gateway/release.json` holds its `version` and the same `server` part: port, heap limit
  and health path.
- A release is made only from committed files, and never with a development version of a core library. `build.json` says which commit it came from.
- Builds are reproducible: the same server code gives the same jar. So a release that changes only the UI doesn't restart the server.

## Scripts

On the development machine, in `core/scripts/`:

| Script | Does |
|---|---|
| `aster-build <id>` | Tests and builds the server and UI into `target/release/<id>/<version>/` |
| `aster-deploy <id>` | `aster-build`, tests on the server's database, copy, activate |
| `aster-rollback <id> [version]` | Activates an earlier release. Without a version, the previous one |
| `aster-ctl <command> <id>` | Runs the same command on the server |
| `aster-tunnel` | Opens the server's gateway at `http://localhost:9200` for as long as it runs |

The server's address and Aster's folder there come from `core/scripts/deploy.local.conf`, which isn't tracked. `deploy.example.conf` shows what
to fill in.

On the server, in `$ASTER_HOME/bin/`, installed and updated by `aster-deploy`:

| Script | Does |
|---|---|
| `aster-ctl <start\|stop\|restart\|status\|logs> <id>` | Controls an application. Works without the gateway |
| `aster-activate <id> <version>` | Switches to a release, as below |
| `aster-create-db <id>` | Creates the schema and login of an application. Run by hand, once |

Switching happens entirely on the server, so losing the connection halfway doesn't leave a mixture.

## Deploying

1. **Build** and run all tests on the development database.
2. **Test on the server's database** through an SSH tunnel. Always, not only when a migration changed: it takes seconds, and the two databases differ in
   more than migrations.
3. **Check** the manifest, the external configuration and that the port isn't used by anything else. Without a configuration, create the folder from
   `config.example/` and stop with instructions.
4. **Copy** the release under a temporary name, compare checksums, then rename it.
5. **Dump the application's schema** to `$ASTER_HOME/backups/<id>/`. The last five are kept.
6. **Switch** `current`, in one step.
7. **Restart**, if the jar, port, heap limit or health path changed. This also writes the `launchd` agent.
8. **Wait** up to 60 seconds for a healthy answer. If it doesn't come, switch back, restart the previous release and report the end of the log.
9. **Clean up:** keep the last five releases, and always the current and previous ones.

Only one deployment of an application runs at a time.

### Rollback and the database

Switching back doesn't undo a migration. So a migration must leave the previous release working: add columns and tables, and remove old ones only a
release later. One that can't do that says so in its `deploy-notes.md`, and going back then means restoring the dump by hand.

## Running

- One LaunchAgent per server, `aster.<id>`. It starts at login and again after a crash, at most every 10 seconds.
- It starts `current/server/app.jar` with the heap limit from the manifest, `aster.home`, and the external configuration folder. Never the `dev` profile.
- `aster-ctl stop` also disables the agent, so the application stays stopped after a reboot. `start` enables it again.
- Every server listens on `127.0.0.1` only.
- A server's own log is in `logs/<id>/`. What it prints before logging starts, such as a missing setting, goes to `logs/<id>/launchd.log`.

## Databases on the server

| Login | May use | Password kept in |
|---|---|---|
| `aster_<id>`, one per application | Its own schema, `aster_<id>` | `config/<id>/application.properties` on the server |
| `aster_test` | Schemas named `aster_*_test` | `~/.aster/server-test-db.properties` on the development machine |

- `aster-create-db` asks for the database's root password on the server, generates the new one and writes the configuration file, readable by the owner
  only. Neither password is shown or stored elsewhere.
- `aster_test` can't open an application's schema, since none ends in `_test`.
- The tests run beside the server's other databases. They are small and take seconds, and never touch the others.

## Can a background server reach other machines?

macOS can block background programs from the home network until someone allows it. Home-backup depends on this, so step 3 finds out.

The sample application gets a second job, `reach`: it connects to an address from the external configuration, and fails if it can't. It is off
unless an address is set. If macOS blocks it:

1. Allow it in the server's privacy settings, at its screen. Then check that it still works after a reboot.
2. If that doesn't last, try LaunchDaemons under the same user. Ones that run as root aren't blocked, but whether that holds for another user has to be
   tested. They need `sudo` to install and to control, which affects the admin pages of step 5. No server runs as root just for this.

## Keeping private settings out of the repository

`core/scripts/hooks/pre-commit` refuses a commit with a private address, a home folder path, an email address, a password, or an untracked kind of file such
as `*.local.*`. `git config core.hooksPath core/scripts/hooks` turns it on, once per checkout.

## First deployment

| # | Who | What |
|---|---|---|
| 1 | Developer | Fill in `deploy.local.conf` |
| 2 | Script | Create `$ASTER_HOME` and install the server's scripts |
| 3 | **Owner of the server** | Run `aster-create-db gateway`, `aster-create-db sample-app` and `aster-create-db --test` there, with the database's root password |
| 4 | Script | Run all tests on the server's MariaDB |
| 5 | Script | Deploy the gateway, then the sample application |
| 6 | Developer | The checks below |
| 7 | **Owner of the server** | Allow network access at the screen if macOS asks, and reboot once when it suits |

**Removing all of it again:** stop both applications, delete the agents `aster.*`, the folder, and the schemas and logins `aster_*`.

## Changes elsewhere

- `design.md`: `release.json`, dumps, `aster-activate`, `aster-create-db` and `aster-tunnel`.
- Sample application 1.1.0: the job `reach`.
- Any fix that MariaDB needs in server core becomes 1.1.1.

## Done when

1. All database tests pass on the server's MariaDB.
2. Both sample SPAs work from the launchpad through the tunnel, as a guest where they are open.
3. A new sample release goes live without restarting the gateway, and a UI-only one without restarting the sample.
4. A release that doesn't become healthy is rolled back by itself, and one with an invalid manifest never gets that far.
5. `aster-rollback` returns to the previous release, also after a migration that only added something.
6. A killed server comes back by itself.
7. After a reboot, a stopped application stays stopped and the others come back.
8. Ports 9000 and 9101 can't be reached from another device.
9. The job `reach` gives a clear answer, before and after a reboot.
10. The server's existing pages, services, scheduled backups and databases work as before.
11. The hook refuses a commit with a private address.

## Decisions made

1. `$ASTER_HOME` is one folder beside the server's other tools.
2. The tests may run in the server's MariaDB, in their own schemas.
3. The server may be rebooted once, near the end, when its owner chooses.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | Approved |
