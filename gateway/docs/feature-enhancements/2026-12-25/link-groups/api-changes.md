# Groups of links

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** released in gateway 1.3.0

## Summary

External links can form groups. All paths are under `/api/gateway`.

## Endpoints

| Method | Path | Access | Notes |
|---|---|---|---|
| GET, POST | `/Admin/Link` | role:admin | **changed**: `group` |
| PUT | `/Admin/Link/{id}` | role:admin | **changed**: `group` |
| GET, PUT | `/Admin/Launchpad` | role:admin | **changed**: `column` of a section |
| GET | `/Launchpad` | open | **changed**: `column` of a section. A tile in a group can have a problem of its own |

## Request / response

A link. `group` has at most 40 characters. If it is `null`, blank or missing, the link is a tile by itself:

```json
{ "id": 1, "section": "Services", "group": "Backups", "name": "Photos", "icon": "image", "color": "#c7f3fd",
  "url": "http://server.example/photos", "access": "open", "healthUrl": null }
```

In `GET /Launchpad`, `problem` of a group is what all its tiles have in common, and its tiles then have none. If only some tiles have a problem, it is `null` for the group and
given for those tiles.

`column` of a section is 1 for the left and 2 for the right. In `PUT /Admin/Launchpad` it is optional: without it, the section stays where it is.

## Client migration notes

None outside the gateway's own pages.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
| 2   | 2026-12-25 | `column` |
