# Feature enhancements: guide

Dated records of feature enhancements: design, API contract, plan and deploy
notes, kept together per feature. Based on the process used in SConsoleNxt.

## Scopes

Each scope of work keeps its own records:

| Scope | Folder | Covers |
|---|---|---|
| Core | `core/docs/feature-enhancements/` | `server-core`, `client-core`, `aster-parent`, scripts, the gateway-app contract |
| Gateway | `gateway/docs/feature-enhancements/` | Gateway server and UI |
| An application | `apps/<id>/docs/feature-enhancements/` | That application's server and UI |

- A feature's server and UI share one folder.
- **A feature that spans scopes** gets a folder in each one, with the same date
  and name. The scope that leads holds the full design; the others record only
  their own changes and link to it.
- A change to the gateway-app contract always has a record in core, and
  updates section 4 of [design.md](design.md) and the Application-Aster Contract
  in Admin > Docs (`contract.md`).
- Platform-wide decisions stay in [design.md](design.md).

## Principles

- **One place per change.** Everything about a feature lives in its folder.
- **Deltas, not current state.** A folder describes what changed at a point in
  time. The code is the source of truth for the current state.
- **Permanent changelog.** Folders are never deleted. Keep `Status` up to date.
- **Public repository.** No hostnames, addresses, user names, secrets or real
  data, including in examples and input files.

## Layout

```
docs/feature-enhancements/
  README.md                  ← points to this guide
  feature-list.md            ← the dated folders, grouped by feature
  YYYY-MM-DD/                ← date the feature was first published
    <feature-name>/          ← kebab-case, one folder per feature
      feature-design.md      ← what and why
      api-changes.md         ← contract for clients
      implementation-plan.md ← how
      deploy-notes.md        ← anything beyond a normal deploy
```

- Add a file only when it has content.
- The date is fixed when the feature is first published. Revisions edit the
  same files and add a row to the revision log.
- Every file starts with its title, then:
  `> Format: see [Feature enhancements README](../../README.md)`
- Every file ends with a revision log: `| Rev | Date | Change |`.

**Different from SConsoleNxt:** there is no `deploy-sql/`, because schema changes are
Flyway migrations in the server's source, and no `deploy-libs/`, because each jar
contains its libraries.

## feature-list.md

Each new dated folder adds a row to its feature's table, or a new section if it
starts a new feature. A revision adds a row only if it changes the feature on a later
date. Status stays in the dated folders.

## feature-design.md

The design decisions: rules, states, data model, UI structure, and touch points
in existing code. No fixed sections. Large UI work can go in a separate
`ui-design.md`.

## api-changes.md

Written for whoever uses the API. Publish it as `proposed` before building the
server side, so the client can work against mocks and report gaps.

```markdown
# <Feature title>

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** yes | no
**Status:** proposed | implemented | deployed

## Summary
## Endpoints
## Request / response
## Client migration notes
## Revision log
```

- **Endpoints:** method, path, access (`open`, `login`, `role:<name>`), and whether it is
  added, changed or removed.
- **Request / response:** JSON examples, including errors.
- **Client migration notes:** what the client must change, or "None".
- Keep every heading. Write "N/A" where one doesn't apply.

For **core**, the API is the public Java and TypeScript surface and the contract. Replace
*Endpoints* and *Request / response* with *Public surface* and *Usage*, and name the version
that carries the change.

| Status | Meaning |
|---|---|
| `proposed` | Published for review; clients may mock against it |
| `implemented` | Built and verified in development |
| `deployed` | Live on the server |
| `released (x.y.z)` | Core only, instead of `deployed` |

## implementation-plan.md

How the design is built: the layers in order, the code touched in each, and how each is
verified. Carries a `Status`: planned, in progress or done.

## deploy-notes.md

Needed only when `aster-deploy` alone isn't enough. In order:

- New external settings, by name and never by value. Add them to `config.example/` too.
- Migrations that are slow, or that need a backup first.
- Order across scopes, such as the gateway before the application.
- Whether rolling back to the previous release is safe.
- Checks after deployment.
