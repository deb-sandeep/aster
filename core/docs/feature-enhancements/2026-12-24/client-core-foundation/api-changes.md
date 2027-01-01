# Client core 1.0.0

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no, first release
**Status:** released (1.0.0). 1.1.0 adds `actionRole` to `jobsRoute`. 1.2.0 shows no menubar when `menu` is left out. 1.4.0 has light dialogs. 1.4.1 puts their footer at the bottom. 1.5.0 adds [alerts](../../2026-12-26/alerts/api-changes.md). 1.6.0 adds [tables](../../2027-01-01/table-controls/api-changes.md).

## Summary

What an SPA can rely on. Everything exported by `@aster/client-core` stays compatible until 2.0.0. Login has only been tested against a stand-in for
the gateway.

## Public surface

| Area | Content |
|---|---|
| Application | `bootstrapAsterApp`, `asterAppConfig`, `AsterAppConfig`, `MenuItem`, `ASTER_APP` |
| Session | `SessionService`: `user()`, `isLoggedIn()`, `hasRole()`, `login()`, `logout()`, `addUnsavedCheck()` |
| Server access | `RemoteService`, `RemoteError`, `DownloadService`, `APIResponse` |
| Client data | `ClientDataStoreService`, `ClientDataTree`, `defineClusters`, `clustersIn` |
| Jobs | `jobsRoute( path, actionRole )`. Without the role, as in 1.0.0, every user sees active buttons |
| Components | `<page-title>`, `<page-toolbar>`, `<toolbar-action>`, `<alerts-display>`, `<closeable-badge>`, `<editable-input>`, `<modal-dialog>` |
| Their services | `Alert.AlertService`, provided by each feature's route; `PageTitleService`; `ModalWaitService` |
| Other | `duration` pipe, `getContrastingTextColor` |
| Files | `assets/styles.css`, `assets/bootstrap-overrides.css` |

### Expected of the gateway

| Address | Behaviour |
|---|---|
| `GET /api/gateway/Session/Me?app=<id>` | `{ id, loginName, displayName, roles }` with the roles in that application, or null for a guest |
| `POST /api/gateway/Session/Logout` | Ends the session |
| `/login?returnTo=<address>` | The login page. It returns only to addresses on the same server |

## Usage

```ts
bootstrapAsterApp( {
  appId: 'sample-app',
  title: 'Sample > Board',
  menu: [
    { routePath: '/notes', iconName: 'journals', label: 'Notes' },
    { routePath: '/jobs', iconName: 'clock-history', label: 'Jobs' },
  ],
  routes: [
    {
      path: 'notes',
      title: 'Notes',
      component: NotesPage,
      providers: [ NotesStore, Alert.AlertService ],
    },
    jobsRoute(),
  ],
} ) ;
```

- `index.html` contains `<app-root>`.
- In `angular.json`, `polyfills` contains `@angular/localize/init`, and `styles` lists, in this order:
  `bootstrap/dist/css/bootstrap.min.css`, `bootstrap-icons/font/bootstrap-icons.min.css`,
  `@aster/client-core/assets/bootstrap-overrides.css` and `@aster/client-core/assets/styles.css`, each under `node_modules/`.

## Client migration notes

For code coming from SConsoleNxtUI's `lib-core`:

| `lib-core` | Client core |
|---|---|
| About 70 lines in `main.ts` | `bootstrapAsterApp` |
| `API_ROOT` and full addresses | Paths relative to the application |
| `<toolbar-action style= (click)= (change)=>` | `bsStyle`, `(action)`, `(toggled)` |
| `EditableInput` | `EditableInputComponent`. Pass a new target object after saving |
| `modalWaitSvc.showWaitDialog = true` | `begin()` and `end()` |
| `ClientDataStoreService.put( cluster, ... )` | `put( scope, cluster, ... )` |
| `defineClusters( path, def )` | `defineClusters( path, scope, def )` |
| `alertService.removeAlert( index )` | `removeAlert( id )` |
| `LocalStorageService` | Client data |

**1.4.0:** dialogs are light grey, and set a dark text colour themselves. Remove light text colours from what an application shows in a `<modal-dialog>`.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | 1.1.0 |
| 3   | 2026-12-24 | 1.2.0 |
| 4   | 2026-12-25 | 1.4.0 |
| 5   | 2026-12-25 | 1.4.1 |
| 6   | 2026-12-26 | 1.5.0 |
