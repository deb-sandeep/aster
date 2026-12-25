# Admin pages and launchpad management: implementation plan

**Status:** in progress

Each layer is tested, committed and pushed before the next one. Server tests run on MySQL and on the server's MariaDB.

| # | Layer | Main parts | Status |
|---|-------|------------|--------|
| 1 | Server core 1.2.0 | `tiles` and `spas[].tile`, time for jobs when a server stops | Done |
| 2 | Scripts | `ExitTimeOut` 30, more patience while unloading | Done |
| 3 | Gateway server | `service/control`, `service/log`, launchpad settings and links, history search, `V2` migration | Done |
| 4 | Gateway UI | Applications, Application, Launchpad and History pages; groups on the launchpad | Done |
| 5 | Sample application 1.2.0 | Jobs tile, `slow` and `slower` jobs, "Crash" and "Become unhealthy" | Done |
| 6 | Rollout | Gateway, then the sample application, then links and the checks below | |

## Choices made while building

- **`JobStopper` is a bean of its own.** The job runner depends on the scheduler, and Spring doesn't wait for a bean that it stops because of another one.
- **A position in a log comes with a key,** which is the file's inode. After `app.log` has been replaced, the new file can be longer than the old one, so the size alone doesn't tell.
- **A filter looks back up to 8 MB by itself** for entries that match. "Load earlier" goes on from there.
- **Starts that a deployment or `aster-ctl` makes aren't crashes.** Both load the agent again, so `launchd` begins to count from 1.
- **Links to file and screen sharing open in the same tab,** since a new one would stay empty.
