# Dialogs as large as their content: client core 1.7.0

> Format: see [Feature enhancements README](../../README.md)

**Breaking:** no
**Status:** released

`modal-dialog` had a fixed size, 500 by 500 pixels unless another was given. That left empty space around short content, and cut off long content.

| Input | Change |
|---|---|
| `width` | Without it, the dialog is as wide as its content. At least 260 pixels |
| `height` | Without it, the dialog is as high as its content |

- No dialog is larger than the window, whatever size is given. Its content scrolls then.
- Messages take their place below the dialog, and stay inside the window too.
- The dialogs of the jobs page and "Session expired" no longer have a fixed height.
- An application that gives a size keeps it. Leave out `height` when taking this version.

## Revision log

| Rev | Date | Change |
|-----|------|--------|
| 1 | 2027-01-01 | Initial version |
