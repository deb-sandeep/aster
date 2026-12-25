# CLAUDE.md

Aster hosts home applications behind one gateway. Read `docs/design.md` before
changing structure, the gateway-app contract or core.

## Public repository

Never put hostnames, IP or MAC addresses, user names, home folder paths, secrets
or real data in tracked files. Real configuration lives outside the repository;
only `config.example/` templates are tracked.

## Development machine

- Run every Java, Maven, Node and npm command through `core/scripts/local/aster-env`. Never change the
  machine's default versions or install global packages: other projects depend on them.
- Only touch database schemas named `aster_*`.
- SQL must run on both MySQL 8.4 and MariaDB. See section 9 of `docs/design.md`.

## Feature enhancements

Follow `docs/feature-enhancements-guide.md`. Core, gateway and each application
keep their own records under `<scope>/docs/feature-enhancements/`. Record a feature
in the scope it changes, and add it to that scope's `feature-list.md`.

## Documentation for admins

Admin > Docs shows the Markdown files in `features/docs/content/` of `app-admin`. Update them in
the same commit as any script, server setting, procedure or part of the architecture that they
describe, or should. They don't cover the pages of the UI. Each `##`, `###` and `####` heading is a page, and must be unique.
Start each one with a one-line summary without links: the page above shows it in a table.

`contract.md` there is what somebody who builds an application works from. Whenever the platform or an application adds or changes something that
applications must do, can use or should copy, or shows that the text is wrong or leaves something out, update it in the same commit. That includes the
manifest, server core, client core, the scripts' expectations and the sample application. Its code must match the code it was taken from.

Give each code block its language after the backticks: one registered in `docs/state/highlight.ts`, such as `java`,
`typescript`, `yaml` or `bash`, `usage` for how to call a script, or `tree` for folders.

Figures are TikZ, in `content/figures/src/`, with the common style `aster-figure.sty`. Build them
with its `build.sh`, look at each preview in `target/`, and embed the SVG as
`![what it shows](figures/fig-name.svg)`. Update a figure together with the text around it.

## UI code

- State lives in route-scoped `@Injectable()` stores, as in SConsoleNxtUI, but in signals: anything a template shows is a signal, a `computed` or
  an input. Signal values are replaced, not changed in place.
- Use client core's shell, components and `RemoteService`. Don't build your own.

### TypeScript style

- Spaces inside parens, brackets and braces: `if( x )`, `foo( a, b )`, `[ a, b ]`, `{ a: 1 }`. A space before every statement-ending semicolon.
  No space after `:` in parameter and field types (`name:string`).
- Wrap at about 90 characters.
- Object literals and inline types with 2 or more properties: one property per line. Short lists of similar items, such as menus, may stay on one line each.
- Wrapped parameters align under the first one. Wrapped conditions break after `&&` and `||`, with operands aligned.
- Wrapped call chains break before `.method(`, indented 4 past the receiver.
- `if` bodies go in braces on their own line. Only guards (`return`, `continue`, `break`, `throw`) may stay on one line.
- One space before a trailing comment. A blank line between separate blocks.

### Template style

- An element with 2 or more attributes puts each on its own line, aligned under the first.
- Never nest elements on one line.
- A blank line between a static element and a following `@if` or `@for`.
