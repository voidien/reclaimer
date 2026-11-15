## A Catcher's computer hears of a crate knocked off course (2026-11-15, tests only)
- Closes the known issue of "CC events, PR 2: the Cargo Railgun and its Catcher": "Not tested: the `false` a Catcher is told for a crate knocked off course (it needs a storm to cross the flight)."
- `CCPeripheralGameTests.aCatchersComputerHearsOfACrateKnockedOffCourse` (main suite, at 276,400 / 600): a real Cargo Railgun fires 40 iron at a Catcher twenty blocks off, and the crate is knocked off course as it leaves (`RailgunFlights.knock`, what a storm does, so no storm is needed). The computer listening to the Catcher hears one `vr_railgun_arrived` with `false`, the Catcher takes nothing, and the crate drifts as a crate from where it was hit.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`, cold, both in `railgun/RailgunFlights.adrift`): the crate knocked off course told as caught ("told as [[vr_railgun_arrived, back, true]]"), and nothing told for it ("the Catcher's computer has heard nothing").
- Docs: `docs/design/ships-and-stations.md`, CC events "Done, PR 2", names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
