## Debug: debug plot entities lists what stands in a vessel's plot (debug-plot-entities)

2026-12-10, a read-only debug command under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`, "The rest").

- Closes: n1128o-debug-plot-entities

## What was built
- `/void_reclaimer debug plot entities [ship]` (`debug/PlotEntitiesReadout`): every entity in the loaded chunks of a vessel's plot (the nearest vessel, or one named as `debug sweep` names them, with the same suggestions), with its type and entity id, its place in the plot and in the world (the ship's logical pose), what it rides and what rides it; at most 40 rows, the rest counted. A plot's entity sections are not counted as accessible, so it reads them chunk by chunk through the accessors the black hole's edge already uses (`mixin/ServerLevelEntitiesAccessor`, `EntitySectionManagerAccessor`): no new mixin. Nothing is loaded and nothing written.
- Row in `docs/debug-commands.md`; the backlog line is gone.

## Tests
- `PlotEntitiesReadoutGameTests.debugPlotEntitiesListsTheSeatInTheDecksPlotAndWhatRidesIt` (main suite): a cow sat on a Create seat aboard a deck; the command's head line names the deck, the seat's row is there with its world place and ends "carries minecraft:cow #id".
- Faults (`tools/fault.py`), 3 of 3 caught: the plot's sections not read (the seat not listed), the riders left out (the seat's row names no cow), the world place given as the plot's (the row lacks the world place).

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): the command sits under `debug plot entities` (room for other plot readouts beside it), finds its ship as `debug sweep` and `debug crash` do, and lists at most 40 entities.

Not seen in a client: chat lines of a debug command only, read in full by the GameTest.
