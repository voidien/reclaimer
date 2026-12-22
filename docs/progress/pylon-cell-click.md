## 2026-12-21: A Shield Pylon answers a click with a Shield Cell it can't take (`pylon-cell-click`)

Found by reading the code in the known-issues sweep.

- A right-click with a Shield Cell in hand on a pylon that takes none (still a ghost, or with all its cells in) did nothing and said nothing. With all four pylons charged it did not raise the Shield either, until the cell was put away.
- Such a click now counts as one with an empty hand: it says how the pylon stands, or raises the Shield. A cell the pylon wants goes in as before.
- Test: `ClimateShieldGameTests.aPylonTakesItsCellsThroughAnyStone` clicks a pylon and its stone with a cell, short of cells and full.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-pylon-cell-click`.

Not seen in a client: the test reads the line, which is the pylon's own readout, unchanged.
