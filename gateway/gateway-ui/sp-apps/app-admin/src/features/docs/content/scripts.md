# Scripts

The scripts that build, deploy, run and look after Aster: what each one is for, what it does and what you can pass to it.

## Overview

Every script at a glance: what it is for, and where it runs.

**On the development machine**, in `core/scripts/local/`:

| Script | Purpose |
|---|---|
| [`aster-env`](#aster-env) | Run a command with Aster's own Java and Node |
| [`aster-create-dev-db-user`](#aster-create-dev-db-user) | Create the local database login |
| [`aster-dev-link`](#aster-dev-link) | Let the local gateway find an application |
| [`dev-gateway.mjs`](#dev-gatewaymjs) | Stand in for the gateway while developing one application |
| [`aster-datarefresh`](#aster-datarefresh) | Replace the local databases with the server's |
| [`aster-test-server-db`](#aster-test-server-db) | Run a project's tests on the server's database |
| [`aster-build`](#aster-build) | Test and build a release |
| [`aster-deploy`](#aster-deploy) | Build a release and make it live on the server |
| [`aster-rollback`](#aster-rollback) | Go back to an earlier release |
| [`aster-ctl`](#aster-ctl) | Start, stop, restart, check, or read logs |
| [`aster-tunnel`](#aster-tunnel) | Open the server's gateway without going through Caddy |
| [`hooks/pre-commit`](#pre-commit-hook) | Refuse commits that would publish something private |

**On the server**, in `$ASTER_HOME/bin/`:

| Script | Purpose | Run by |
|---|---|---|
| [`aster-create-db`](#aster-create-db) | Create an application's schema, login and configuration | You, once per application |
| [`aster-create-admin`](#aster-create-admin) | Create an admin, or let one back in | You, when needed |
| [`aster-ctl`](#aster-ctl) | The same as on the development machine | You, or the script of that name there |
| [`aster-backup`](#aster-backup) | Save every schema and the configuration | `launchd`, each night at 01:30 |
| [`aster-activate`](#aster-activate) | Switch to a release, or back if it isn't healthy | `aster-deploy` and `aster-rollback` |

`aster-deploy` copies the server's scripts from `core/scripts/server/` each time. Change them there: changes made on the server are overwritten.

## Common tasks

Which command to use for the usual jobs.

| Task | Command |
|---|---|
| Deploy a new version | Raise the version, commit, then `aster-deploy <id>` |
| Undo a deployment | `aster-rollback <id>` |
| See what is running, and the last backup | `aster-ctl status` |
| Find out why an application fails | `aster-ctl logs <id>` |
| Work with real data | Stop the local servers, then `aster-datarefresh` |
| Get back in after losing every admin password | On the server, `aster-create-admin <login name>` |
| Back up now | On the server, `aster-backup` |

The version is in `app.json` or, for the gateway, `release.json`.

## Conventions

What the names, folders and exit codes on these pages mean.

- **`<id>`** is an application's ID, as in its `app.json`: lowercase letters, digits and hyphens, such as `sample-app`. The gateway's is `gateway`.
- **`$ASTER_HOME`** is Aster's folder on the server. On the development machine it is `~/.aster/home`.
- **Exit codes:** 0 is success, 1 a failure and 2 wrong arguments, unless stated otherwise. A failure prints its reason.
- **Paths:** run the scripts as `core/scripts/local/<name>`. Those that use the server find the repository themselves, so they work from any folder.
  To run one through a link, the script must resolve it: only `aster-datarefresh` does.

### Setup, once

What each machine needs before the scripts work.

| Where | Step |
|---|---|
| Development machine | Unpack Java 25 and Node 24 as `java-25/` and `node-24/` in `~/.aster/toolchain/` |
| | `core/scripts/local/aster-create-dev-db-user` |
| | `git config core.hooksPath core/scripts/hooks` |
| | Copy `core/scripts/local/deploy.example.conf` to `deploy.local.conf`, and fill it in |
| Server, for tests | `aster-create-db --test` |
| Server, for each application | `aster-create-db <id>` |

The scripts are on the server only after the first `aster-deploy`. That run copies them, and then stops because the test login or the
application's configuration is missing. Do the server's steps, and run it again.

`deploy.local.conf` is never tracked. It holds:

| Setting | Meaning |
|---|---|
| `ASTER_SERVER` | `user@server` for `ssh`, with a key that needs no password |
| `ASTER_SERVER_HOME` | Full path of Aster's folder on the server, without spaces |

Needed by `aster-build --server-db`, `aster-deploy`, `aster-rollback`, `aster-ctl`, `aster-tunnel`, `aster-test-server-db` and `aster-datarefresh`.

## Development scripts

Set up the development machine, and work there with tools, tests and real data.

### aster-env

Runs a command with Aster's own Java and Node.

```usage
aster-env <command> [args ...]
```

Only that command sees them, Java 25 and Node 24, so the machine's default versions stay as they are. Every
Java, Maven, Node and npm command of Aster goes through it, for example `core/scripts/local/aster-env mvn verify`.

| Parameter | Meaning |
|---|---|
| `<command> [args ...]` | The command to run, as you would type it |
| `ASTER_TOOLCHAIN` (environment) | Folder with `java-25/` and `node-24/`. Default: `~/.aster/toolchain` |

**Exit codes:** 2 if there is no command or the toolchain is missing, otherwise the command's own.

### aster-create-dev-db-user

Creates the local database login.

```usage
aster-create-dev-db-user
```

The login is `aster_dev`, for MySQL. It can only use schemas named `aster_*`. Asks for the MySQL root password, which isn't stored. The new
password is generated and saved in `~/.aster/dev-db.properties`, which only you can read. No parameters.

Changes nothing if that file or the login already exists.

### aster-dev-link

Lets the local gateway find an application.

```usage
aster-dev-link <id> ...
```

Links an application's `app.json` and built UI into `~/.aster/home/apps/`, in the layout of a deployment, so that a gateway running locally finds
it. Run it once per application. A new UI build shows without linking again.

| Parameter | Meaning |
|---|---|
| `<id> ...` | One or more applications, such as `gateway sample-app` |
| `ASTER_HOME` (environment) | Default: `~/.aster/home` |

Refuses if a real release is in the way.

### dev-gateway.mjs

Stands in for the gateway while you develop one application.

```usage
aster-env node core/scripts/local/dev-gateway.mjs <app.json> [port]
```

Plays the gateway for one application: a login that only asks who to be, the access rules of `app.json`, and forwarding to the application's server
on this machine, also of WebSockets. It lets everybody in, so it listens on `127.0.0.1` only and must never be deployed. Runs until Ctrl+C.

| Parameter | Meaning |
|---|---|
| `<app.json>` | The application's manifest |
| `[port]` | Default: 9099. The sample application's `npm run gateway` uses 9100, like the real gateway in development, so only one of them can run |

### aster-datarefresh

Replaces the local databases with a fresh copy of the server's.

```usage
aster-datarefresh [id ...]
```

**Local data in the schemas it copies is lost**, apart from the saved copy below.

| Parameter | Meaning |
|---|---|
| `[id ...]` | What to copy. Default: every application with a configuration on the server, and the gateway |

1. Stops if a local application to be refreshed is running, judged by its development port.
2. Makes the dumps on the server through SSH, and checks that they are complete. Until all are there, nothing local changes.
3. Saves the local schema, replaces it, and puts the old data back if that fails.

It only reads from the server. The dumps and the old local data of the last 5 refreshes are in `~/.aster/data-refresh/<time>/`. The copy includes
users, password hashes and history, so these files are readable only by you. Files in the server's `data/` folders aren't copied.

If it fails while replacing, applications it had already finished keep the new data.

### aster-test-server-db

Runs a project's tests on the server's database.

```usage
aster-test-server-db <folder> [Maven arguments]
```

Runs the tests of one Maven project on the server's MariaDB, through an SSH tunnel on local port 13306, in schemas named `aster_*_test`. Meant for
core, which isn't deployed by itself: `aster-deploy` does this for applications.

| Parameter | Meaning |
|---|---|
| `<folder>` | A folder with a `pom.xml`, such as `core/server-core` |
| `[Maven arguments]` | Passed on, such as `-Dtest=JobTest` |

Needs the login of `aster-create-db --test` on the server. The first time, it copies that login's settings to `~/.aster/server-test-db.properties`.

**Exit codes:** 1 if the tunnel can't be opened, 2 for wrong arguments, otherwise Maven's own.

## Releases

Build a version, make it live on the server, or go back to an earlier one.

### aster-build

Tests an application and builds a release of it, without deploying.

```usage
aster-build <id> [--server-db]
```

Tests and builds one application into `target/release/<id>/<version>/`, with checksums. `aster-deploy` calls it. Run it alone to check a
release without deploying.

| Parameter | Meaning |
|---|---|
| `<id>` | The application, or `gateway` |
| `--server-db` | Also run the server's tests on the server's database |

- Works on a separate copy of the **last commit**, in `target/build/<id>/`. It doesn't disturb servers running from the working copy.
- Refuses if the application's folder has uncommitted changes, or uses a development version of core.
- Checks the manifest, and that every SPA in it was built.
- Server and UI are built at the same time. Their logs are `server.log`, `server-db.log` and `ui.log` in the build folder.

### aster-deploy

Builds the last commit and makes it live on the server.

```usage
aster-deploy <id>
```

The version must be new: one that is already on the server is refused.

| Parameter | Meaning |
|---|---|
| `<id>` | The application, or `gateway` |

![The main steps: build and test on the development machine; then on the server copy, save the schema, switch and restart. If it isn't healthy within 60 seconds, the server goes back to the release before](figures/fig-deploy.svg)

1. Updates the scripts on the server, and checks the version and the application's configuration.
2. Runs `aster-build <id> --server-db`.
3. Copies the release and compares its checksums.
4. Makes sure the nightly backup is installed, and fetches the server's latest one into `~/.aster/server-backups/`, which keeps 5.
5. Runs [`aster-activate`](#aster-activate) on the server, which restarts the application if needed and goes back if it isn't healthy.

An application that was stopped is started. After exit code 1, the server still runs what it ran before.

### aster-rollback

Makes an earlier release the current one again.

```usage
aster-rollback <id> [version]
```

It makes the same health check as a deployment.

| Parameter | Meaning |
|---|---|
| `<id>` | The application, or `gateway` |
| `[version]` | A release still on the server, such as `1.1.0`. Default: the one that was current before |

**It doesn't undo changes to the database.** Check the release's `deploy-notes.md`, if there is one, before going back. Running it twice without a
version returns to where you started.

## Running applications

Control and reach what runs on the server, from the development machine.

### aster-ctl

Starts, stops, restarts or checks an application, or shows its logs.

```usage
aster-ctl <start|stop|restart|logs> <id>
aster-ctl status [id]
```

Controls applications on the server, whether or not the gateway runs. Works the same on both machines: the one on the development machine calls the
server's through SSH.

| Command | What it does |
|---|---|
| `status [id]` | Version, port, state, process and memory. Without an ID: every application, and the time of the last backup |
| `start <id>` | Starts it and waits up to 60 seconds until it is healthy |
| `stop <id>` | Stops it. It stays stopped after a reboot |
| `restart <id>` | Stops and starts it |
| `logs <id>` | The last 60 lines of `launchd.log` and `app.log`. It doesn't follow them |

The states are `healthy`, `not healthy`, `crashed, starting again` and `stopped`. Stopping gives running requests and jobs 20 seconds to finish.

**Exit codes:** 1 if the application isn't deployed or doesn't become healthy.

### aster-tunnel

Opens the server's gateway without going through Caddy.

```usage
aster-tunnel
```

Opens the server's gateway at `http://localhost:9200` until Ctrl+C, past Caddy and its certificate. Useful when those are the problem. No
parameters. Use Chrome or Firefox: Safari refuses the login cookie there.

## Server scripts

Prepare applications, admins and backups on the server itself.

Run these on the server, as `$ASTER_HOME/bin/<name>`.

### aster-create-db

Creates an application's database, login and configuration.

```usage
aster-create-db <id> ...
aster-create-db --test
```

Creates an application's schema, a login limited to it, and `config/<id>/application.properties` with a generated password. Add the application's
other settings to that file, following its `config.example/`.

| Parameter | Meaning |
|---|---|
| `<id> ...` | One or more applications |
| `--test` | Instead, the login for tests, limited to `aster_*_test`. Saved in `config/test-db.properties` |

Uses your own database login if it is an administrator, and otherwise asks for the root password. Changes nothing for an application whose file or
login already exists.

### aster-create-admin

Creates an admin, or lets one back in.

```usage
aster-create-admin <login name>
```

Creates an admin and prints a one-time password for the first login. For an existing user, it resets the password and makes the user an enabled
admin again. The gateway must be running.

| Parameter | Meaning |
|---|---|
| `<login name>` | 2 to 64 lowercase letters, digits, `.`, `-` or `_`, starting with a letter or digit |

The password is shown only in this terminal, never in a log. If it fails, see `logs/gateway/create-admin.log`.

### aster-backup

Saves every database and the configuration.

```usage
aster-backup [--install]
```

Saves the schema of every application and the whole `config/` folder into `backups/nightly/<time>/`, and keeps the last 14. The folder contains
database passwords, so only you can read it.

| Parameter | Meaning |
|---|---|
| none | Back up now |
| `--install` | Let `launchd` do it each night at 01:30. `aster-deploy` does this |

If something can't be saved, the rest is, in a folder ending in `-incomplete`, and the exit code is 1. Those folders don't count towards the 14 and
aren't removed. The nightly run writes to `logs/backup.log`.

These backups are on the server's own disk. The copies that `aster-deploy` fetches are the only ones elsewhere. Files in `data/` aren't included.

**To restore**, stop the application, and load the file into an empty schema:

```usage
gunzip -c backups/nightly/<time>/<id>.sql.gz | mariadb <schema>
```

### aster-activate

Switches to another release, and back if it isn't healthy.

```usage
aster-activate <id> <version>
aster-activate <id> --previous
```

Makes a release that is already on the server the current one. `aster-deploy` and `aster-rollback` call it, so you rarely need to.

| Parameter | Meaning |
|---|---|
| `<version>` | The release to switch to |
| `--previous` | The release that was current before |

- Restarts the server only if its jar, port, memory or health address changed, or if it isn't healthy now.
- Before a restart, saves the schema in `backups/<id>/`, which keeps 5.
- If the application isn't healthy within 60 seconds, prints the end of its logs and goes back to the release before. Without one, the application is stopped.
- Removes older releases beyond the last 5, but never the current or the previous one.
- Only one activation of an application runs at a time. If one was cut off, the message names the empty folder to remove.

## Pre-commit hook

Refuses commits that would publish something private.

`core/scripts/hooks/pre-commit` runs on each commit, once `core.hooksPath` is set. It takes no parameters and refuses:

- build output, logs, keys, `.env` and `*.local` files, and database dumps
- added lines that look like a private address, a home folder path, a `.local` host name, a MAC address, a personal mail address or a password

It finds common cases, not all of them. If it is wrong about a line, correct the pattern instead of skipping the hook.
