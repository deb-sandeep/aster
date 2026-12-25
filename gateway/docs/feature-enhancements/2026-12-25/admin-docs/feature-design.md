# Documentation in the admin pages

> Format: see [Feature enhancements README](../../README.md)

**Status:** built

A feature **Docs** in `app-admin`, for whoever runs Aster: a tree of contents, one page per topic, and a search. The menu's last entry opens it.

## Content

- **It shows [docs/operations-guide.md](../../../../../docs/operations-guide.md), and has no text of its own.** So the repository and the application can't disagree.
- Scripts come first. The admin pages themselves aren't described: they should explain themselves.
- The text is built in. A change to the guide reaches the server with the next release of the gateway.
- `CLAUDE.md` asks for the guide to be updated together with whatever it describes.

## From Markdown to pages

| In the file | In the application |
|---|---|
| The title | A book, at the top of the tree |
| Headings `##` and `###` | A topic each, with an address such as `/admin/docs/aster-ctl` |
| Deeper headings | Part of the page |
| A link to a heading, `#aster-ctl` | Opens that topic |
| A link to another file of the repository | Plain text |

Headings must differ from each other, across all books. Otherwise the documentation doesn't open, and the browser's console says why.

**Another book:** add a Markdown file to `docs/`, and one line to `state/library.ts`.

## Choices

- **`marked`** turns Markdown into HTML. It is one small package without dependencies.
- **The HTML is trusted**, unlike anything a user enters, because it is built in from this repository.
- **Loaded only when opened**, about 90 kB, so the other admin pages stay as light as before.
- On a phone, the contents take the place of the text, and a button switches between them.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
