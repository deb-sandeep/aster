# Routing, registry and launchpad

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no, first version
**Status:** implemented

## Summary

What the launchpad and every application's UI can call. All of it answers in the `AR` envelope.

## Endpoints

| Method | Path | Access | Change |
|---|---|---|---|
| GET | `/api/gateway/Launchpad` | open | added |
| GET | `/api/gateway/Session/Me?app=<id>` | open | added |
| POST | `/api/gateway/Session/Logout` | open | added |
| GET | `/login?returnTo=<address>` | open | added. A page, in development only until step 4 |

Any method and path under `/api/<id>/` goes to that application.

## Request / response

`GET /api/gateway/Launchpad`, the `data` part:

```json
[
  {
    "section": "Platform",
    "tiles": [
      {
        "appId": "sample-app",
        "name": "Board",
        "icon": "journals",
        "color": "#c7fdca",
        "url": "/apps/sample-app/board/",
        "problem": null
      }
    ]
  }
]
```

- It holds only what the current user may open. Sections without a tile are left out.
- `problem` is `null`, `DOWN`, `JOB_FAILED` or `JOB_OVERDUE`. The first that applies, in this order.

`GET /api/gateway/Session/Me?app=sample-app`, the `data` part. It is `null` for a guest:

```json
{
  "id": 2,
  "loginName": "asha",
  "displayName": "Asha",
  "roles": [ "operator" ]
}
```

- `roles` are those in the given application, and empty for an unknown one. For `gateway`, an admin has the role `admin`.

Core's endpoints are there too, such as `/api/gateway/Job` and `/api/gateway/NVPConfig`. They need the role `admin`, except
`/api/gateway/ClientDataStore/Personal/**`, which needs a login.

Errors made by the gateway for `/api/<id>/`:

| Status | Message | When |
|---|---|---|
| 400 | Invalid path | An odd path |
| 401 | Please log in | A guest, where a login is needed |
| 403 | You are not allowed to do this | The role is missing |
| 404 | Not found | Unknown application, or `/actuator` |
| 503 | The application is down | It doesn't accept the connection |

## Client migration notes

None. Client core 1.0.0 and later already work this way.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | Implemented. Core's endpoints and the role `admin` |
