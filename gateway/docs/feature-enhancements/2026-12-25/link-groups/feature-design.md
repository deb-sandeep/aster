# Groups of links, and a denser launchpad

> Format: see [Feature enhancements README](../../README.md)

**Status:** built

Applications outside Aster can have several pages worth a tile. Until now only the tiles of one of Aster's own applications could form a group, so
each such application needed a section of its own.

## Groups of links

- A link has an optional **group**. Links with the same group in the same section are shown together, with the group's name as the heading.
  Upper and lower case make no difference, as for sections.
- A group can be moved and hidden as a whole, and so can each link in it. Its `item_key` is `group:<section>/<group>`, so a renamed group loses
  its place.
- A group with one link stays a group.
- Admin > Launchpad has a field for the group, which suggests the groups that the section already has.

**Problems.** The tiles of an application share its problem, but each link has its own health address. If all tiles of a group have the same problem, the group
shows it once. Otherwise each tile shows its own.

## Layout

- Sections are in two columns from a width of 900 pixels, filled row by row. The order stays as chosen, and folding a section doesn't move
  others to the other column.
- Each group has a row of its own. Tiles without a group share rows.
- Tiles are 110 pixels wide instead of 150. On a phone there are still two side by side.

## Data

Migration `V3` adds `external_link.group_name`, null for a link by itself. The previous release ignores the column, so it can be rolled back.

## Revision log

| Rev | Date       | Change          |
|-----|------------|-----------------|
| 1   | 2026-12-25 | Initial version |
