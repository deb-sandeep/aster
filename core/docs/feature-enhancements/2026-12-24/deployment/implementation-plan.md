# Deployment: implementation plan

> Format: see [Feature enhancements README](../../README.md)

**Status:** done

Implements [feature-design.md](feature-design.md).

| Layer | Content | Status |
|---|---|---|
| 1 | `release.json`, reproducible jars, the sample's `reach` job | Done 2026-12-24 |
| 2 | Build, deploy, rollback, control and tunnel scripts, and those for the server | Done 2026-12-24 |
| 3 | The commit hook | Done 2026-12-24 |
| 4 | Database logins, and all tests on MariaDB | Done 2026-12-24 |
| 5 | Server core 1.1.1, a fix found by layer 4 | Done 2026-12-24 |
| 6 | First deployment: gateway 1.0.0 and sample application 1.1.0 | Done 2026-12-24 |
| 7 | The design's "done when" checks | Done 2026-12-24 |

## Deploying

Once per checkout: copy `core/scripts/deploy.example.conf` to `deploy.local.conf` and fill it in, and run `git config core.hooksPath core/scripts/hooks`.
Once per application: `bin/aster-create-db <id>` on the server.

Then raise the version in `app.json`, commit, and run `core/scripts/aster-deploy <id>`. It takes about a minute. `core/scripts/aster-tunnel` opens the
server's launchpad at `http://localhost:9200`.

## What MariaDB showed

70 of server core's 71 tests passed at first. The other one had found a real fault: when two jobs ended together, one could lose its result, and stay "running" in
the history. Saving a result also cleaned up old runs, and that touched the other job's row, which MariaDB refuses and MySQL allows. The clean-up is now
separate. Section 9 of [design.md](../../../../../docs/design.md) has the rule that follows.

## Choices made while building

- **`aster-build` works on a copy of the last commit**, in `target/build/<id>/`. So nothing uncommitted gets in, and servers running from the working copy
  aren't disturbed.
- **`aster-create-db` uses your own database login if it is an administrator**, and asks for the root password only otherwise.
- **Deploying an application that was stopped starts it.**
- **The manifest is checked with the application's own libraries**, taken from its jar. An application without a server will need another way.
- **LaunchAgents are enough.** The network permission lasts, so LaunchDaemons aren't needed. macOS may ask again after a Java update: if `reach`
  fails with "No route to host", look at the server's screen or its privacy settings.
- **Until login exists, `/login` on the server shows the launchpad.**

## Checks

| # | "Done when" | Result |
|---|---|---|
| 1 | All tests pass on the server's MariaDB | Passed: server core 73, gateway 92, sample 14 |
| 2 | The SPAs work through the tunnel | Passed: Board opens, Control asks for a login |
| 3 | A release without restarting the gateway, or the sample if only its UI changed | Passed |
| 4 | An unhealthy release is rolled back, an invalid manifest is refused | Passed: the previous release was healthy again after 63 s |
| 5 | Rollback, also over a migration | Passed. The migration case was run on the development machine |
| 6 | A killed server comes back | Passed, after 3 s |
| 7 | After a reboot, a stopped application stays stopped | Passed. The gateway was up 14 s after the reboot |
| 8 | Ports can't be reached from another device | Passed |
| 9 | Whether a background server can reach another machine | Blocked at first ("No route to host"). Works since the owner allowed it at the server's screen, also after a reboot |
| 10 | Everything else on the server works as before | Passed: services, pages, databases and settings compared before and after |
| 11 | The hook refuses a private address | Passed |

Memory just after starting: about 410 MB for each server.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | Checks after a reboot |
