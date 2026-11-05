## Showcase, blocks: a hall of every block, item and fluid
- The blocks wing of the showcase (`debug/showcase/blocks/`, `docs/showcase/blocks.md`): seven galleries of blocks, an archive of every item and a row of fluid tanks, slots 0 to 8.
- **Sorting:** `BlockCategories.of(path)` puts each block of `ModBlocks.BLOCKS` in a gallery by its id (hull, asteroid rock, ores, machines, Earth, relic), and anything no rule names in the catch-all gallery, so a block added later always shows. Blocks without an item are technical and left out. Unit tested (`BlockCategoriesTest`).
- **Layout (`Pedestals`):** pale plates every 3 blocks in rows of 12, a Holo Projector behind every three naming them left to right in plain English (the items' own names), and a room as deep as its rows. Stairs are turned to show their steps, a pillar stands on each axis, the hull door is placed as a player would, sliding and iris hatches are doors of four, a viewport pane is two joined.
- **Blocks that change the world when placed** hang in glow item frames: Data Monolith and Shield Pylon (each notes itself in its level's list and draws a ghost), Station Core (joins the station list, which speeds the Replicator near it) and Relay (writes its relay row). Every other block was checked for `onPlace`, `setPlacedBy` and `onLoad`: Backup Core registers only when a real player places it, the Helm grows its top, the rest only set an owner or read a signal.
- **Items archive:** chests of one of every item of ours, the creative tab's order first and anything it leaves out after; each chest's holo names its first and last item.
- **Fluids:** a filled Create fluid tank per fluid, apart so they don't join, each named on a holo.
- **Checks:** every gallery's GameTest confirms each piece it means to show is there (a door's two halves, a pillar's axis, a frame holding its item, a chest's items, a tank's fluid), and that each projector shows names, not lang keys.

## Ideas for the owner
- A Ponder-like "what is this" key in the showcase: look at a block and its gallery's holo highlights its name, so a hall of 40 blocks reads without counting from the left.
