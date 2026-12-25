# Backups: deploy notes

> Format: see [Feature enhancements README](../../README.md)

## First deployment

1. On the server, `aster-create-db home-backup`.
2. Create a restic repository with `restic init`, and its password file in `config/home-backup/`, where the nightly backup saves it.
3. Create the login for the restore test and its credentials file, also there. It may use only its test schemas:

   ```sql
   CREATE USER aster_restore_test@localhost IDENTIFIED BY '...' ;
   GRANT ALL ON `aster\_restore\_test\_%`.* TO aster_restore_test@localhost ;
   ```

4. Add the settings that `config.example/` lists. While the old jobs run, leave `aster.jobs.screenshots.active` out, and set another time with
   `aster.jobs.databases.schedule`.
5. `aster-deploy home-backup`, then run the jobs `databases` and `restore-test` once.

## Taking over

One kind at a time. The old and the new job must never both be on.

**Databases:**

1. Turn off the old job. This needs `sudo`. Without `disable`, it would come back at the next start of the machine:

   ```bash
   sudo launchctl disable system/<label>
   sudo launchctl bootout system/<label>
   ```

2. Change `repository`, `password-file` and `restic-host` to those of the old job, so that its restore points go on. The host must be the same, as retention goes
   by it.
3. Remove `aster.jobs.databases.schedule`, restart the application, run the job, and compare the restore points.

**Screenshots:**

1. Turn off the old job in the same way, with `gui/<user id>/<label>` and without `sudo`.
2. Set `aster.jobs.screenshots.active`, `ssh-host` and `source-folder`. Restart, and run the job. It only copies.
3. If the images are right, set `delete-at-source` and restart.

**Going back:** turn the new job off. Then `launchctl enable` the old one, and run its project's deploy script.

Then remove the old pages, and change the links on the home page. Done on 2026-12-25.

## Rolling back

Version 1.0.0 is the first. There is nothing to go back to: `aster-ctl stop home-backup` stops it, and the old jobs don't depend on it.

## Aster's own databases

One login that can only read covers all of them:

```sql
CREATE USER aster_backup@localhost IDENTIFIED BY '...' ;
GRANT SELECT, SHOW VIEW, TRIGGER, EVENT ON `aster\_%`.* TO aster_backup@localhost ;
```

Put it into a credentials file in `config/home-backup/`, and name it as a server, for example `servers.aster`. **Each new application's
schema has to be added** to `servers.aster.databases`, followed by a restart of home-backup.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
| 2   | 2026-12-25 | Old jobs must also be disabled, or they return after a restart |
| 3   | 2026-12-25 | Old pages removed |
| 4   | 2026-12-25 | Aster's own databases |
