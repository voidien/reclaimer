## schematic-in-plot-test: test only: a schematic deployed in a ship's plot is neither in reach nor printed (2026-11-29)
The known-issues sweep (the owner, 2026-11-28), test only, decided alone (row `n1129c-da-schematic-in-plot-test`). Known issue L113 said the ships'-plot part of `SchematicPrint.inReach` and `use` was untested: printing onto a ship comes later (the owner's answers), so a schematic deployed in a plot is not printed, and no test had put one there.

- **Test.** `SchematicPrintGameTests.aSchematicDeployedInAShipsPlotIsNotPrinted`, at (545_000, 230, 9_000): the 4 x 3 x 2 L schematic deployed in open space beside the body is in reach (`inReach`); moved to just above a 3 x 3 deck in its plot, with 7 iron to pay for it carried, a click does not go to it and a use finds no ghost (`use` gives `NO_GHOST`), twice: with the body sent beside it, and with the body's place set beside it in the plot itself (`setPosRaw`).
- **Found: a body can't stand in a plot.** A test player teleported beside the schematic in the plot stood beside the deck in the world instead (a probe: sent to x 20,481,029, it stood at x 544,997), so in the game a schematic deployed in a plot is out of reach by distance before the plot check is read: the check is a second guard. The test's second step sets the place raw, as nothing in the game does, so the plot check alone decides it and its faults show.
- L113 keeps its other two parts (the Swarm's one-block outline near an unfinished schematic, a printed lever used by a click).
- Nothing the game does changed.

Faults caught: 2 of 2 (after a first version caught 0 of 2, for the reason above): `inReach` without its plot check (the click went to the schematic in the plot); `use` without its plot check (it printed there, 2 of the 7 iron paid).

## Decisions pending (for the owner)
- None.
