## Tests: the tank-aboard-a-ship test runs in its own batch, so no other test's ship takes its removed ship's plot (2026-12-01)
- **Red full CI of bfc8ecc99** (the Omen, seed 103693587, lane 2): `DustTankGameTests.aTankAboardAShipSpillsWhereTheShipIs` failed with "a tank in a gone ship's plot spilled [] and holds {}".
- **Cause:** the test removes its deck, waits 5 ticks, then calls the left tank's `spill` to show the guard for a tank in a gone ship's plot (`DustTankBlockEntity.spill`: no ship at the block and the block in the plots, so nothing spills). It ran in the shared default batch, and Sable gives a removed ship's plot to the next ship any test makes: within those 5 ticks another test's ship took the plot, so `Ships.shipAt` found a live ship at the tank's block, and the tank spilled (and emptied) at that ship's place in the world, where the test does not look. Nothing in the game changed between the last green run (841bc1381) and this one; the dust code is as it was. In play a tank's removal comes with its ship's, so the 5-tick gap is the test's own.
- **Fix (test only):** the test runs in its own batch, `dust_tank_ship`, so no other test makes a ship beside it, and before it reads the guard it checks that no ship has the plot, failing with "the gone ship's plot was given to another ship before the tank's guard was read" if one ever does.
- **Tests:** `fastTest` passed, and the test passed in its own batch (`All 1 required tests passed`). Fault (`tools/fault.py`): the tank's gone-plot guard turned off (`if (false)` in `DustTankBlockEntity.spill`) was caught: "a tank in a gone ship's plot spilled [DustSpill[centre=(2.04810335E7, 1.5, 2.04810325E7), ...".
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- None.
