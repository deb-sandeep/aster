# Login, users and home network access

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** proposed

## Summary

The real login behind the session API that applications already use, and the API of the admin pages. All paths are under `/api/gateway`.

## Endpoints

| Method | Path | Access | Change |
|---|---|---|---|
| POST | `/Session/Login` | open | added |
| GET | `/Session/Me?app=<id>` | open | `mustChangePassword` added |
| POST | `/Session/Logout` | open | unchanged |
| PUT | `/Account/Password` | login | added |
| GET | `/Account/Session` | login | added |
| DELETE | `/Account/Session/{id}` | login | added. Own sessions only |
| GET, POST | `/Admin/User` | role:admin | added |
| GET, PUT, DELETE | `/Admin/User/{id}` | role:admin | added |
| POST | `/Admin/User/{id}/ResetPassword` | role:admin | added |
| PUT | `/Admin/User/{id}/Role` | role:admin | added. Replaces the roles in one application |
| GET, DELETE | `/Admin/User/{id}/Session` | role:admin | added. `DELETE` ends all of them |
| GET | `/Admin/Role` | role:admin | added. The roles that each application declares |

## Request / response

`POST /Session/Login`. The answer sets the session cookie and is the same as that of `/Session/Me`:

```json
{ "loginName": "asha", "password": "..." }
```

`POST /Admin/User`:

```json
{ "loginName": "asha", "displayName": "Asha", "gatewayRole": "USER" }
```

Its answer, and that of `ResetPassword`, has the one-time password, which can't be asked for again:

```json
{ "id": 7, "oneTimePassword": "..." }
```

`GET /Admin/User/7`:

```json
{
  "id": 7,
  "loginName": "asha",
  "displayName": "Asha",
  "gatewayRole": "USER",
  "enabled": true,
  "mustChangePassword": false,
  "createdAt": "2026-12-24T10:00:00Z",
  "lastLoginAt": "2026-12-24T18:30:00Z",
  "roles": { "sample-app": [ "operator" ] }
}
```

`PUT /Admin/User/7/Role`:

```json
{ "appId": "sample-app", "roles": [ "operator" ] }
```

| Status | Message | When |
|---|---|---|
| 400 | Says what is wrong | An invalid login name or password |
| 401 | Wrong login name or password | Also for an unknown or disabled user |
| 403 | You are not allowed to do this | Not an admin, or a foreign or missing `Origin` |
| 409 | Says why | The login name exists, or it is the last admin |
| 429 | Too many attempts. Try again in N seconds | With a `Retry-After` header |

## Client migration notes

None for applications that use client core. Any other client must send `POST`, `PUT` and `DELETE` from Aster's own address, which browsers do by themselves.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
