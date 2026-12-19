## Debug: bay diff, what a Repair Bay's hold would make of a vessel's copy

- Closes: n1218k-idea-bay-diff
- `/void_reclaimer debug bay diff [ship]`: read only, the named vessel or the nearest. Of its saved copy's blocks, how many it holds now, are ghosts already, empty, not loaded, no longer its own or of a mod that is gone; then the ghosts a hold would leave, those over `blockWear.mostGhosts` (owed to the next hold) and those reaching no block of the vessel, or why a hold would mark nothing (a split piece, nothing empty). Nothing is marked, saved or loaded (`BayCopies.diff`, `debug/BayDiffReadout`).
- Tests: `BayDiffReadoutTest` (the lines for a damaged vessel, a split piece, a whole vessel), `BayDiffGameTests.aBlockLostSinceTheCopyReadsAsMarkedAndNothingIsMarked`.
- Not seen in a client: a debug command's chat lines.

## Decisions pending (for the owner)
- None.
