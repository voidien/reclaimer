## Tools: plot-chunks, which chunks of a vessel's plot exist and are loaded (2026-12-19, plot-chunks)

The owner's Build it on `n1218k-idea-plot-chunks` (the bay-work review found a "whole vessel loaded" check that walked the plot's box and waited for ever on an empty corner chunk).
- Closes: n1218k-idea-plot-chunks
- `/void_reclaimer debug plot chunks [ship]` (`debug/PlotChunksReadout`): read only, the nearest or named vessel's block box in chunks, how many have a Sable holder (and of those, how many the level has loaded), how many have none, the holders outside the box, and a map (`#` held and loaded, `h` held not loaded, `.` none) up to 32 chunks a side.
- Listed in `docs/debug-commands.md` (a script row and a task row).

Tests: `PlotChunksReadoutTest` (an L-shaped box's corner, a holder outside the box, a box too wide to map); GameTest `PlotChunksGameTests.anLShapedDecksEmptyCornerChunkReadsAsHavingNoHolder` (the L-shaped deck of the bay-work test, read by the readout). Faults: 2 in `~/Projects/reclaimer-audit/solo-1219b/plot-chunks/faults.txt`.

Not seen in a client: a debug readout, checked by the GameTest.

Known issues: none.

## Decisions pending (for the owner)
- None.
