## UI 6.4a: sectors in progress on the Planetary Grid (2026-11-07)
- Plan step 6.4a, built to the owner's answers of 2026-11-07 (on the decisions page, relayed by `reclaimer`): a third state on the grid for a sector whose Terraforming Spire tower is charging or pulsing.
- **The server's list of towers** (`terraform/SpireList`, `terraform/Spires`): an attachment `spires` on the Earth level, **not saved**, one row per assembled tower in a loaded chunk (where, its sector, whether it is at work). A tower writes its row from its own tick, and only when the row changes. Breaking or replacing the Spire removes it (`SpireBlock.onRemove`), and so does its chunk unloading (`ChunkEvent.Unload`). A far sector shows only whether it is restored.
- **What the grid carries** (`earth/PlanetMarks`, component `planet_marks`, synced but not saved): three bit sets, sectors in progress (at work and not yet restored), sectors with a tower, and sectors with a raised Data Monolith. They are refreshed with the map once a second. 6.4b will draw the towers and Monoliths.
- **On the grid** (`client/hud/PlanetaryGridLayer`): an amber plus (`Kit.CAUTION`) in a sector in progress, and "m in progress" in amber under "n of 16 sectors restored". The tooltip gets the same line. Both lines are now right-aligned to the map's right edge, and the backdrop widens to the left to hold them. Before, the centred count ran off the right of the screen.
- Tests: unit `SpireListTest` (3: bits per sector, off-planet rows, replace), `PlanetMarksTest` (4); GameTest `aTowerAtWorkShowsOnTheGrid` (an idle tower is listed, not in progress; a pulsing one is; a restored sector is not; a broken Spire's row goes at once). It checks its own sector only, as another test's tower may be at work elsewhere.
- **In-game checklist:** hold a Planetary Grid (`/give @s void_reclaimer:planetary_grid`) on Earth near a tower; start a pulse on an assembled tower with its cost in and its shaft turning. An amber plus appears on that sector within a second, with "1 in progress" under the count, and goes when the pulse ends and the sector turns green. Fly far enough that the tower's chunk unloads: the plus goes, and the sector shows only its colour.

## Known issues
- No GameTest covers a chunk unloading taking its tower off the list: a GameTest holds its chunks, and GameTest runs save no chunks. The unload handler is a few lines in `Spires.onChunkUnload`.

## Ideas for the owner
- A `debug spires` command listing the towers the server sees (where, sector, at work), as `debug village` does for a Monolith: today the list can only be seen through the grid.

## Decisions pending (for the owner)
- None left: the owner answered on 2026-11-07. In progress is amber (`Kit.CAUTION`), not cyan; the two lines under the map stay; there is no saved Spire list, so only towers in loaded chunks are marked.
