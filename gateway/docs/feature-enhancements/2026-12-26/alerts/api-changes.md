# Alerts: API

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** implemented

Under `/api/gateway`. All need a login, except the count.

| Call | Purpose |
|---|---|
| `GET /Alert/Count` | `{ unread, urgent }`. `null` for a guest. `urgent`: an unread error or worse still lasts |
| `GET /Alert?app=&severity=&open=&unread=&pinned=&page=0&size=50` | A page of alerts. Every filter is optional |
| `PUT /Alert/{id}/Read/{true or false}` | Marks one as read or unread |
| `PUT /Alert/{id}/Pinned/{true or false}` | Pins or unpins one |
| `PUT /Alert/Read?upTo={id}` | Marks all as read that the user may see, up to this ID |

```json
{ "alerts": [ { "id": 7, "appId": "sample-app", "appName": "Sample", "severity": "ERROR",
                "title": "Job tidy failed", "detail": "...", "link": "/admin/apps/sample-app",
                "raisedAt": "...", "lastAt": "...", "occurrences": 3, "resolvedAt": null,
                "read": false, "pinned": false } ],
  "page": 0, "totalPages": 1, "totalAlerts": 1,
  "apps": [ { "id": "sample-app", "name": "Sample" } ] }
```

An alert that the user may not see gives 404, like one that doesn't exist.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2026-12-26 | Initial version |
