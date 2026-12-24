# Client core foundation: implementation plan

> Format: see [Feature enhancements README](../../README.md)

**Status:** done, released as 1.0.0. Login is still to be checked against the real gateway.

Implements [feature-design.md](feature-design.md). SConsoleNxtUI is only read, never changed. Every layer ends with the tests, the library build and the demo
build passing.

| Layer | Content | Status |
|---|---|---|
| 1 | Workspace: library, unit tests, demo application | Done 2026-12-24 |
| 2 | Styles, font | Done 2026-12-24 |
| 3 | Simple components and the duration pipe, on signals | Done 2026-12-24 |
| 4 | `RemoteService`, `RemoteError`, `ModalWait`, `DownloadService` | Done 2026-12-24 |
| 5 | `SessionService` | Done 2026-12-24 |
| 6 | `bootstrapAsterApp`, page header, menubar | Done 2026-12-24 |
| 7 | `ClientDataStoreService`, `ClientDataTree` | Done 2026-12-24 |
| 8 | Jobs page | Done 2026-12-24 |
| 9 | Release 1.0.0 | Done 2026-12-24 |

## Commands

Run in `core/client-core`, through `../scripts/aster-env`:

| Command | Purpose |
|---|---|
| `npm test` | Unit tests |
| `npm run build` | The library, into `dist/client-core/` |
| `npm start` | The demo application, which uses the library's source directly. Never released |
| `npm run gateway` | `core/scripts/dev-gateway.mjs`, a stand-in for the gateway, which the demo needs. A server on port 9100 is optional |
| `npm run release` | Tests, builds and packs into `releases/` |

## Choices made while building

- **Angular's own library builder** instead of `ng-packagr`. Angular 22 generates it for new libraries, and it copies assets too.
- **The wait picture is drawn with CSS.** The licence of SConsole's `modal-wait.gif` isn't known, and this repository is public.
- **Quicksand** ships in one format, WOFF2, with its licence.
- The header has a placeholder Aster logo.
- **Client core expects three things of the gateway:** `GET /api/gateway/Session/Me?app=<id>` returns the user with their roles in that
  application, or null for a guest; `POST /api/gateway/Session/Logout`; and a login page at `/login?returnTo=<address>`, which must accept only
  addresses on the same server.
- A guest who only looks at a page is never sent to the login page by client data. Personal settings are then empty.
- **`ToolbarAction`'s colour is `bsStyle`, not `style`.** Angular 22 takes `style` for the HTML attribute, and the colour was ignored.
- **`PageTitle` also works in a feature without pages.** In SConsoleNxtUI it shows only the title of a nested page.
- The browser tab shows the page's title and then the application's.
- A click beside an open dialog keeps the keyboard focus, so Escape still works.
- **Unions in public or protected members have a name.** TypeScript writes an unnamed one in varying order into the type definitions, and
  the packed file then differs between builds.
- A text changed in `EditableInput` shows once the parent passes a new target object.

## Checks

- Unit tests for server access, session, menubar, client data and the components with behaviour.
- The demo beside SConsoleNxtUI in the browser: header, menubar and page body have the same sizes, colours and text sizes.
- The jobs page and client data against a real `server-core` server on MySQL.
- A throwaway application that installs only the packed file.
- Login is tested against a stand-in until the gateway exists. It is checked again in step 4 of the platform's build order.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version; layers 1 to 3 done |
| 2   | 2026-12-24 | Layers 4 to 7 done |
| 3   | 2026-12-24 | Layers 8 and 9 done |
