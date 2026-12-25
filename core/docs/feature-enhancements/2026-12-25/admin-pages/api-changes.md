# Exported tiles and orderly shutdown

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** released in server core 1.2.0

The core part of the gateway's [admin pages](../../../../../gateway/docs/feature-enhancements/2026-12-25/admin-pages/feature-design.md).

## Summary

| Part | Change |
|---|---|
| Manifest | `tiles` and `spas[].tile` added |
| Server core 1.2.0 | Reads them. Running requests and jobs get up to 20 seconds to finish when the server stops. A job that takes longer is recorded as failed. `aster.job-stop-seconds` (18) changes the time for jobs |
| `launchd` agents | `ExitTimeOut` 30, instead of the default of 5 seconds |

## Manifest

| Field | Required | Notes |
|---|---|---|
| `spas[].tile` | no | `false` leaves out the tile that every SPA has |
| `tiles[].spa` | yes | ID of an SPA in the same manifest |
| `tiles[].path` | yes | Page inside the SPA. Begins with `/`, without `..`, `//`, `?` or `#` |
| `tiles[].name`, `icon`, `color` | yes | As for an SPA |
| `tiles[].access` | no | Can only narrow the SPA's access. A role must be in `roles` |

Two tiles can't have the same `spa` and `path`.

## Client migration notes

Existing manifests stay valid. An application that uses the new fields needs server core 1.2.0 for the check when it is built, and gateway 1.2.0 on the server.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
