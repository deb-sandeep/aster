# Routing, registry and launchpad: implementation plan

> Format: see [Feature enhancements README](../../README.md)

**Status:** done

Implements [feature-design.md](feature-design.md).

| Layer | Content | Status |
|---|---|---|
| 1 | Registry, access rules, path check, status, with unit tests | Done 2026-12-24 |
| 2 | Routing of APIs, WebSockets and SPA files, the gateway's own API, tested in front of stand-in applications | Done 2026-12-24 |
| 3 | Client core 1.2.0: no menubar for an application without a menu | Done 2026-12-24 |
| 4 | `aster-dev-link` and the launchpad | Done 2026-12-24 |
| 5 | The design's "done when" checks | Done 2026-12-24 |

## Running it

Once per machine: the steps in the [sample's plan](../../../../../apps/sample-app/docs/feature-enhancements/2026-12-24/basic-app/implementation-plan.md),
client core 1.2.0 (`npm ci` and `npm run release` in `core/client-core`, from its release tag), `npm ci` in `gateway-ui`, and
`core/scripts/aster-dev-link gateway sample-app`.

Then, with every command through `core/scripts/aster-env`:

| Folder | Command | Purpose |
|---|---|---|
| `gateway-ui` | `npm run build` | The launchpad, into `dist/home` |
| `gateway-server` | `mvn package` | Tests and builds `target/app.jar` |
| `gateway-server` | `java -jar target/app.jar --spring.profiles.active=dev` | The gateway: `http://localhost:9100`. Creates its schema, `aster_gateway` |
| `gateway-ui` | `npm start` | The launchpad with live reload, port 4200, in front of the running gateway |

In IntelliJ, `Aster servers` starts the gateway and the sample server, and `Launchpad UI (live, 4200)` the last command.

The sample server runs as before. Its SPAs come from their last build. `/login` changes who you are.

## Choices made while building

- **Port 9100 in the `dev` profile.** 9000 is often taken on a development machine. A deployed gateway uses 9000.
- **One filter makes the `X-Aster-*` headers trustworthy**, before anything else runs. Core's own code then works in the gateway as in any application.
- **Core's endpoints are under `/api/gateway` too**, such as `/api/gateway/Job`. They need the role `admin`, which `Session/Me?app=gateway` reports.
- **`ETag` comes from time and size.** By time alone, a browser would keep the newer page after a rollback.
- **`TestDb` is a second copy.** It moves to a library with the next server.

## Checks

| # | "Done when" | Result |
|---|---|---|
| 1 | Launchpad opens both SPAs, reload works | Passed in the browser |
| 2 | Every rule as guest, user and operator | Passed: each rule in a test, and a sample of paths on the running servers |
| 3 | Forged headers and odd paths | Passed, automated |
| 4 | Another release without a restart | Passed, automated |
| 5 | A broken `app.json` changes nothing | Passed, automated |
| 6 | Tiles turn red when the server stops | Passed: after 9 s, and clear 10 s after starting it again |
| 7 | A failed `tidy` turns them red | Passed in the browser |
| 8 | WebSocket, live stream, 300 MB upload | Passed, automated |
| 9 | Phone width | Passed at 375 px |
| 10 | Memory use | 392 MB after the walkthrough, 409 MB after 2,000 more requests, with a 256 MB heap limit |

All of it on MySQL. MariaDB is tested before the first deployment.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-24 | Initial version |
