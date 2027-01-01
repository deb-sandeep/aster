# Tiles for the pages of Aster itself

> Format: see [Feature enhancements README](../../README.md)

**Status:** built, in gateway 1.3.0

The section "Aster Platform" had one tile, Admin, which led to the applications. Now each admin page has a tile of its own: Applications, Docs,
History, Launchpad and Users. The Admin tile is gone, since it led to the same page as Applications.

- They are for admins only, as the pages are.
- An admin can order and hide them like other tiles, except **Launchpad**: it leads to the page where hidden tiles are shown again.
- They aren't a group, because the section contains nothing else.
- **Mail** is in the section "Aster Services" since gateway 1.5.2, beside applications that serve others, such as the AI hub.
- Icons and names are those of the menu in `app-admin`. A new page there needs a tile in `LaunchpadService` too.

## Data

No migration. Keys are `tile:gateway/admin/<page>`. The setting of `tile:gateway/admin` is forgotten after 90 days, like that of any tile that is gone.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
| 2   | 2027-01-01 | Mail in "Aster Services" |
