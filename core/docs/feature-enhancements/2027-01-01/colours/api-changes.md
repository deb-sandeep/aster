# Brighter pages and darker text: client core 1.8.0

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** released

The font is thin, so dark grey on light grey was hard to read.

| Variable | Before | Now |
|---|---|---|
| `--body-background` | `#f1f1f1` | `#fbfbfb` |
| `--body-foreground` | `#1f1f1f` | `#111111` |
| `--quiet-foreground` | | New, `#4d4d4d`. For notes and labels beside the text that matters |

- Applications used `#666`, `#888` or `#999` for quiet text. Use the variable instead when taking this version.
- White panels hardly differ from the page now. Give them a border.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Initial version |
