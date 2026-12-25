# Client core foundation

> Format: see [Feature enhancements README](../../README.md)

**Status:** approved

The first release of `@aster/client-core`: SConsoleNxtUI's `lib-core`, moved to the current Angular version, plus a
shared application shell. Implements section 7 of the [platform design](../../../../../docs/design.md).

## Scope

| In | Not yet |
|---|---|
| Existing `lib-core` components and services | Widgets from `perf-analysis` |
| `AppShell` and `bootstrapAsterApp` | Phone layouts, except where the launchpad needs them |
| Login state and session expiry | The login page (gateway) |
| Shared styles and assets | Dark theme |

## State: the main decision

SConsoleNxtUI keeps state in plain fields on route-scoped services, and Angular 19 refreshes the screen after every
event. **Angular 22 no longer does this by default.** A component refreshes when a signal it shows changes, or when an event or
input reaches it. A plain field changed after an API call can leave the screen out of date, with no error.

| Option | For | Against |
|---|---|---|
| **A. Signals in the same stores** (chosen) | Works with Angular's defaults; missed refreshes can't happen for signal state | Templates read `store.notes()` instead of `store.notes` |
| B. Plain fields, with every component set to `Eager` and `zone.js` added | Code looks the same as SConsoleNxtUI | Works against the framework; one forgotten setting gives a stale screen |

With A, the SConsoleNxtUI pattern stays: route-scoped services act as stores, survive leaving and re-entering the route, and use no state library.
Only the fields change.

```ts
@Injectable()
export class BoardStore {

  private api = inject( BoardApiService ) ;

  readonly notes = signal<Note[]>( [] ) ;
  readonly openCount = computed( () => this.notes().filter( n => !n.done ).length ) ;

  async load() {
    this.notes.set( await this.api.getNotes() ) ;
  }
}
```

**Rule:** anything a template shows is a signal, a `computed` or an input. Signal values are replaced, not changed in place.

## Package

- Built with Angular's library builder, in its own workspace at `core/client-core/`.
- Packed as `aster-client-core-<version>.tgz` into `core/client-core/releases/`, which isn't tracked. Applications refer to that file by
  relative path and version.
- A fresh checkout builds client core first. `aster-build` does this when the file is missing.
- npm records a checksum for the file. A rebuilt package must be identical, or installation fails. The build checks this by packing twice.

| Library | Starting version |
|---|---|
| Angular | 22.3 |
| ng-bootstrap | 21 |
| Bootstrap | 5.3 |
| Bootstrap Icons | 1.13 |

Angular, ng-bootstrap and Bootstrap are peer dependencies, so an application has one copy of each.

## AppShell

An SConsoleNxtUI application copies about 70 lines into `main.ts`. An Aster application writes:

```ts
bootstrapAsterApp( {
  appId: 'sample-app',
  title: 'Sample > Board',
  menu: [
    { routePath:'/notes', iconName:'journals', label:'Notes' },
    { routePath:'/archive', iconName:'archive', label:'Archive' },
  ],
  routes: featureRoutes,
} ) ;
```

- Sets up routing, HTTP with the CSRF token, the API address and the error handler.
- Shows the page header, feature menubar, wait dialog and page body, in the same layout and colours as SConsoleNxtUI.
- Highlights the menu icon from the current address, so links, reloads and bookmarks all work. Applications no longer track `selected`.
- `label` is new. It is the icon's tooltip and accessible name.
- A menu item can name a `role`, and is hidden from users without it. The API rules still do the protecting.
- `newTab` items use the normal address. The `index.html?goto=` form isn't needed.
- An application can pass extra Angular providers.

The header's logo links to the launchpad, and its right side shows the user's name with a logout action, or a login link.

## Components

| Component | Change from `lib-core` |
|---|---|
| `PageHeader` | User area; Aster logo; text from the shell |
| `FeatureMenubar` | Selection from the address; labels; roles |
| `PageTitle`, `PageToolbar`, `CloseableBadge`, `EditableInput` | Signal inputs, same look |
| `ToolbarAction` | Outputs renamed from `click` and `change`, which clash with browser events of the same name, to `action` and `toggled`. Input `style` renamed to `bsStyle` |
| `AlertsDisplay`, `AlertService` | List held in a signal |
| `ModalDialog` | Closes on Escape and keeps keyboard focus inside. Light grey with dark text since 1.4.0 |
| `ModalWait` | Counts open requests. A single flag lets the first of two calls hide the dialog too early |

## Services

**`RemoteService`** keeps its methods (`getPromise`, `postPromise`, `putPromise`, `putJsonPromise`, `deletePromise`) and unwraps `AR`.

- Paths are relative to the application: `getPromise( '/Board/Note' )` calls `/api/<app-id>/Board/Note`.
- It rejects with a `RemoteError` instead of text: `message`, `status`, `errorId` and `data`. Printed as text it gives the message, so
  `alerts.error( String( e ) )` works.
- Status 401 is handled centrally, as below. A 503 from the gateway says that the application is down.

**`SessionService`** is new. It reads the current user from `/api/gateway/Session/Me` when the application starts, and offers `user()`,
`isLoggedIn()` and `hasRole( role )` as signals.

- When a request gets 401, the browser goes to the login page and returns to the same address afterwards.
- An application with unsaved work can register a check, which shows a "session expired" message instead of leaving at once.
- In development without a gateway, a small stand-in answers for it, so applications contain no code for this.

**Client data:** `ClientDataStoreService` and `ClientDataTree` gain a scope. A tree declares it once, as `shared` or `personal`, so
settings can't be written to the wrong place by accident:

```ts
export const BOARD_CLUSTERS = defineClusters( 'board', 'personal', { name:'Board' } ) ;
```

`DownloadService` and the duration pipe come over unchanged. `LocalStorageService` isn't carried over: it adds nothing to the browser's own, and settings belong in client data.

## Jobs page

A ready-made feature that any application with jobs can add to its menu, based on Capitalyst's job run screen. It lists the jobs, runs
one on request, and searches, shows and deletes the history, including remarks and stack traces.

## Styles and assets

- `styles.css`, `bootstrap-overrides.css`, the Quicksand font and the icons ship inside the package.
- Each SPA includes them in its own build, instead of the shared `/core-assets/` folder.
- Colours and sizes stay CSS variables with SConsoleNxtUI's names.
- SConsole's logo and icons are replaced by an Aster set.

## Conventions

SConsoleNxtUI's house style for TypeScript and templates applies unchanged. It is copied into this repository's `CLAUDE.md`, and the
steps in its "Creating a new application" guide are replaced by `aster-new-app`.

## Tests

SConsoleNxtUI has no UI tests. Client core gets a small set, because every application depends on it:

- `RemoteService`: unwrapping, each error status, wait dialog counting.
- `SessionService`: login state, return after login, unsaved work.
- `FeatureMenubar`: selection from the address, roles.
- `ClientDataTree`: scope, names, unknown clusters.

Appearance is checked in the browser, side by side with SConsoleNxtUI.

## Decisions

| # | Decision | Outcome |
|---|---|---|
| D1 | State held in signals | Accepted: option A |
| D2 | `RemoteService` rejects with a `RemoteError` | Accepted |
| D3 | `ToolbarAction` outputs renamed | Accepted |
| D4 | Unit tests for client core | Accepted |

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
| 2   | 2026-12-24 | Approved |
| 3   | 2026-12-24 | Shared jobs page |
| 4   | 2026-12-24 | Angular's own library builder instead of `ng-packagr` |
| 5   | 2026-12-24 | `bsStyle`; gateway stand-in for development |
| 6   | 2026-12-25 | Light dialogs |
