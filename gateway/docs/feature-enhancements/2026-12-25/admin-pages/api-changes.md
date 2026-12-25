# Admin pages and launchpad management

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** yes, `/Launchpad` only. Its one client, the launchpad, is part of the same release
**Status:** released in gateway 1.2.0

## Summary

Control of applications, their logs, the history, and the arrangement of the launchpad. All paths are under `/api/gateway`.

## Endpoints

| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/Admin/App` | role:admin | The gateway and every application, with state |
| GET | `/Admin/App/{id}` | role:admin | Details, jobs and last exit |
| POST | `/Admin/App/{id}/{Start,Stop,Restart}` | role:admin | 202. 409 if something is under way |
| GET | `/Admin/App/{id}/Log` | role:admin | Files with size and date |
| GET | `/Admin/App/{id}/Log/{file}?before=&after=&key=&level=` | role:admin | A part of a file |
| GET | `/Admin/App/{id}/Log/Search?text=&level=&file=` | role:admin | At most 500 entries |
| GET | `/Admin/App/{id}/Log/{file}/Download` | role:admin | The file, unpacked |
| DELETE | `/Admin/App/{id}/Log` | role:admin | Cleans the logs |
| GET, PUT | `/Admin/Launchpad` | role:admin | Everything in order, also hidden entries; `PUT` saves order and visibility |
| GET, POST | `/Admin/Link` | role:admin | External links |
| PUT, DELETE | `/Admin/Link/{id}` | role:admin | External links |
| GET | `/Admin/Audit?user=&action=&target=&result=&from=&to=&page=` | role:admin | History |
| GET | `/Admin/Audit/Action` | role:admin | The actions that occur, to filter by |
| GET | `/Launchpad` | open | **changed**: groups |

## Request / response

`GET /Admin/App`, one element. `lastExit` is `null` if there was none, and `pid`, `uptimeSeconds` and `memoryMb` without a process:

```json
{
  "id": "sample-app", "name": "Sample", "version": "1.2.0",
  "state": "RUNNING", "manifestProblem": null, "canControl": true, "jobs": [],
  "pid": 1235, "uptimeSeconds": 86400, "memoryMb": 410,
  "lastExit": { "reason": "Killed: 9", "at": "2026-12-25T10:00:00Z" }
}
```

`GET /Admin/App/{id}/Log/{file}`. `start` and `end` are positions in the file: earlier entries come with `before=<start>`, new ones with `after=<end>&key=<key>`.
`restarted` says that the file has begun again since:

```json
{
  "start": 51200, "end": 65536, "key": "12345", "restarted": false,
  "entries": [ { "at": "2026-12-25 10:00:00.276", "level": "INFO", "requestId": "cac89eff1036", "text": "..." } ]
}
```

`GET /Launchpad`. `name` and `problem` of an entry are for groups, and `null` for a single tile or link:

```json
[ { "section": "Platform",
    "entries": [
      { "name": "Sample", "problem": null,
        "tiles": [ { "name": "Board", "icon": "journals", "color": "#c7fdca", "url": "/apps/sample-app/board/", "newTab": false, "problem": null } ] } ] } ]
```

`problem` is `DOWN`, `JOB_FAILED`, `JOB_OVERDUE`, or the new `STOPPED` and `STARTING`.

## Client migration notes

None outside the gateway's own pages.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
