# Alerts: server core 1.3.0 and client core 1.5.0

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** implemented

The design is in the [gateway's record](../../../../../gateway/docs/feature-enhancements/2026-12-26/alerts/feature-design.md).

## Contract

An application may leave events in `$ASTER_HOME/alerts/<id>/`. Section 4 of [design.md](../../../../../docs/design.md) has the format. An application that
doesn't is as valid as before.

## Server core

| New | Purpose |
|---|---|
| `Alerts` | A bean with `raise( Alert )` and `resolve( key )` |
| `Alert`, `Severity` | What is reported |

A failed job is reported by the gateway. Don't raise an alert for it too.

## Client core

| New | Purpose |
|---|---|
| Bell in the page header | Unread alerts of the user. Nothing to do for an application |
| `AlertCountService` | `count()` and `refresh()`, for the page that shows alerts |

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2026-12-26 | Initial version |
