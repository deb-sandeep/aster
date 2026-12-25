# UI folders that follow the layout

> Format: see [Feature enhancements README](../../README.md)

**Status:** built, in gateway 1.3.0

The folders of a UI should show what is on the screen: SPAs, their features, and the pages of each feature. The rules are in section 8 of the
[platform design](../../../../../docs/design.md). This applies them to the gateway and the sample application. Nothing changes for users.

## Changes

| Before | Now |
|---|---|
| `gateway-ui/projects/`, `sample-app-ui/projects/` | `sp-apps/`, since each folder in it is an SPA. `projects` was only Angular's default |
| All files of a feature in one folder | `pages/`, `components/`, `state/` and `api/` |
| Features `app` and `user` in `app-admin` | `apps` and `users`, as in the menu and the addresses |
| Feature `log` in `app-admin` | Part of feature `apps`: it is a panel on the application page and was never in the menubar |
| `tsconfig.json` of the gateway UI listed only `app-home` | Lists `app-admin` too |

`client-core` keeps `projects/`, because it holds a library and its demo, not SPAs.

Addresses, SPA names, npm scripts and `dist/` stay the same, so building and deploying do too.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
| 2   | 2026-12-25 | Features `app` and `user` renamed to `apps` and `users` |
