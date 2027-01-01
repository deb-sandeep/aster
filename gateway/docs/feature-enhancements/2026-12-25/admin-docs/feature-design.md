# Documentation in the admin pages

> Format: see [Feature enhancements README](../../README.md)

**Status:** built, in gateway 1.3.0. Revisions 9 and 10 in gateway 1.3.2. Revisions 11 and 12 are not released yet

A feature **Docs** in `app-admin`, for whoever runs Aster: a tree of contents, one page per topic, and a search. The menu's last entry opens it.

## Content

- **The text is in Markdown files in `content/`** of the feature, and nowhere else. `scripts.md` describes the scripts,
  `contract.md` how to build an application and dock it, and `architecture.md` the platform.
- The admin pages themselves aren't described: they should explain themselves.
- The text is built in. A change to it reaches the server with the next release of the gateway.
- `CLAUDE.md` asks for it to be updated together with whatever it describes.

## From Markdown to pages

| In the file | In the application |
|---|---|
| The title | A book, at the top of the tree |
| Headings `##` to `####` | A topic each, with an address such as `/admin/docs/aster-ctl` |
| Deeper headings | Part of the page |
| The first paragraph below a heading | The topic's summary. A page with topics below it lists them in a table, each with its summary |
| A code block with a language | Coloured by highlight.js, with the languages registered in `state/highlight.ts`. `usage` and `tree` are our own |
| A link to a heading, `#aster-ctl` | Opens that topic |
| A link to a heading in another book, `scripts.md#aster-ctl` | The same |
| A link to another file of the repository | Plain text |

Headings must differ from each other, across all books. Otherwise the documentation doesn't open, and the browser's console says why.

**Another book:** add a Markdown file to `content/`, and add it to `state/library.ts`.

Each topic starts with a summary of one line, without links.

## Figures

- Drawn in TikZ, one `fig-<name>.tex` each in `content/figures/src/`. `aster-figure.sty` holds the common fonts, colours and shapes.
- `build.sh` there makes the SVGs in `content/figures/`. **They are tracked**, so building and deploying Aster needs no LaTeX. Changing a figure needs a TeX
  distribution and Poppler.
- A click on a figure shows it as large as the window. On a phone it is larger than the screen, and scrolls.
- The build copies them to `/admin/figures/`. The same relative address works in the repository and in the application.

## Choices

- **`marked`** turns Markdown into HTML. It is one small package without dependencies.
- **The HTML is trusted**, unlike anything a user enters, because it is built in from this repository.
- **Loaded only when opened**, about 90 kB, so the other admin pages stay as light as before.
- **Back** and **Forward** in the toolbar go through the pages that were visited, like those of the browser. **Previous** and **Next** at the end of each page go
  through the tree, in reading order.
- On a phone, the contents take the place of the text, and a button switches between them.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
| 2   | 2026-12-25 | The text moved here from `docs/operations-guide.md`, which is gone |
| 3   | 2026-12-25 | Summaries, in a table on the page above |
| 4   | 2026-12-25 | Aster Architecture |
| 5   | 2026-12-25 | Figures |
| 6   | 2026-12-25 | A page for each service of the platform, so topics go one level deeper |
| 7   | 2026-12-25 | Core libraries |
| 8   | 2026-12-25 | Coloured code |
| 9   | 2026-12-25 | Application-Aster Contract, and links between books |
| 10  | 2026-12-25 | Contract: running other programs, and answering with a file |
| 11  | 2026-12-25 | Architecture: plain HTTP leads to HTTPS |
| 12  | 2026-12-25 | Contract: adding a new application's schema to home-backup |
| 13  | 2027-01-01 | Back and Forward in the toolbar, Previous and Next at the end of each page. Gateway 1.5.3 |
| 14  | 2027-01-01 | Tables are at most 800 pixels wide. Gateway 1.5.3 |
