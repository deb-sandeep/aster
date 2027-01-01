# Help

> Format: see [Feature enhancements README](../../README.md)

**Status:** built, in ai-hub 1.1.0

A feature **Help** in `app-hub`, for whoever uses the hub: a tree of contents, one page for each topic, and a search. It is the last entry of the menu, and open to every
role. It works like Docs in Aster's admin pages:

- **Back** and **Forward** in the toolbar go through the pages that were visited, like those of the browser.
- **Previous** and **Next** at the end of each page go through the tree, in reading order.

## Content

Markdown files in `content/` of the feature, one for each book:

| File | Book | Covers |
|---|---|---|
| `start.md` | Getting started | What the hub is for, words, roles, first setup, connecting an application |
| `pages.md` | Pages of the hub | Each page: what it shows, its options, how to use it |
| `routing.md` | How a model is chosen | Tiers, fallbacks, holds, `when`, budgets, the cache |
| `calling.md` | Calling the hub | The API, for whoever writes a program |
| `problems.md` | Troubleshooting | Alerts, and remedies by symptom |

- **It describes what the code does**, not what the design planned. Change it in the same commit as a page, an option, a rule or an alert that it describes.
- **Headings `##` to `####` are pages**, and must differ from each other, across all books. Each starts with a summary of one line.
- **Links:** `#roots` and `pages.md#roots` lead to a topic, and `/live` to a page of the hub. A link that leads nowhere becomes plain text.
- Code blocks are `bash`, `json` or without a language. Another one has to be registered in `state/highlight.ts`.
- **Icons:** `:bi-activity:` is an icon of Bootstrap, and `:tier-local:` the dot of a tier. An icon at the start of a heading is also shown in the contents.
  A page of the hub has its icon from the menu, and so do the links to it.

## Language

The manual is written in plain, professional English:

- One idea in each sentence, and no sentence of more than about 25 words.
- No colloquial expressions, and no contractions except in texts quoted from the pages.
- Terms are used as defined under Terminology. Names of buttons and fields are quoted exactly.
- Difficult concepts get an explanation and an example, even if the topic becomes longer.

## Screenshots

They are in `content/screenshots/`, and embedded as `![what it shows](screenshots/live.png)`. A click enlarges them.

**`src/take-screenshots.js` takes all of them**, in about half a minute. It opens the real pages, but answers their requests itself with made-up data, so nothing of a
real hub gets into this public repository, and the pictures fit together: the same job is on Live, in the audit and on Try it. Run it again after a page has changed, and
look at the result. If it reports `unknown` requests, a page asks for something that the script doesn't have yet.

## Choices

- **The viewer is a copy of that of Docs**, with icons added. Moving it to client core would also need a release of the gateway. That is worth doing when either
  of them changes, or a third application wants a manual.
- **Loaded only when opened**, about 50 kB, so that the other pages stay as light as before.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Initial version |
| 2 | 2027-01-01 | Back and Forward in the toolbar, Previous and Next at the end of each page |
| 3 | 2027-01-01 | Icons and screenshots. The titles of a job's and an application's page have a space before the name |
| 4 | 2027-01-01 | Rewritten in simpler, professional language, with more explanations |
| 5 | 2027-01-01 | Tables are at most 800 pixels wide. New screenshots, since the tables of the hub's pages are as wide as their content |
| 6 | 2027-01-01 | "What the hub does" begins with routing, its main function |
| 7 | 2027-01-01 | New topic "Sorting and filtering tables", and new screenshots |
