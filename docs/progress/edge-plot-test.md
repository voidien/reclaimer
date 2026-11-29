## The edge leaving alone an entity in a ship's plot has its GameTest (known issue L162, 2026-11-29)
- **What changed:** test only, but for a visibility: `BlackHoleLoose.leftAlone` is public, so a GameTest asks the rule itself. Its fifth case, an entity in a ship's plot (whose place is in the ship's own coordinates, not where the world has it), had no test, as a plot lies where Sable puts it, never by a black hole a test can choose. Nothing the game does changed.
- **Saved data:** none.
- **Where:** `blackhole/BlackHoleLoose` (`leftAlone`, private before).
- **Tests:** GameTest `BlackHoleLooseGameTests.anEntityInAShipsPlotIsLeftAloneByTheEdge`: an item judged at a deck's spot in its plot (`Ships.shipAt` finds the deck there) is left alone, and the same item judged where it lies in the open, well clear of the deck, is not, so only its place differs. `whatTheEdgeLeavesAloneIsNotTaken`'s javadoc now points at it.
- **Faults:** 1 of 1 caught: the plot rule left out (`Ships.shipAt` not asked), the item judged in the plot is taken.
- **Decided alone:** row `n1129c-da-edge-plot-test` (a test, the decide-and-log trial).
- Not seen in a client: nothing a player sees changed.

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- None.
