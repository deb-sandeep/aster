# Screenshots, the journey: deploy notes

> Format: see [Feature enhancements README](../../README.md)

The migration `V3` adds one table. The previous release works with it, so a rollback needs nothing else.

In the external configuration, with a copy of the file made first:

```properties
aster.jobs.study-sessions.active=true
home-backup.study.database=<one of the databases that are backed up>
```

Restart the application and run the job `study-sessions` once. It should report the number of sessions, and `GET /Study` should have topics.
