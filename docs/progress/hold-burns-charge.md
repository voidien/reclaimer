## A script's hold burns charge on the way (2026-11-15, tests only)
- Closes the known issue of "CC item 2, PR G: `holdPosition`" (2026-11-11): "No GameTest shows that the thrusters do the braking (fuel or charge drawn): `Autopilot.atRest` is unit-tested, and its use in the tick is one line no test fails without."
- `AeronauticsGameTests.aScriptsHoldPositionBurnsChargeOnTheWay` (aero suite, X 383,000): the rig's ship, its script's dampener off, is sent with `holdPosition(x, y, z)` to a spot six blocks north. 150 ticks on its Helm is within half a block of the spot and its electric thrusters have spent at least 2,700 FE of their 32,000 (`HOLD_CHARGE_USED`; it spent 3,617). A helper, `thrusterCharge`, adds up the charge of every electric thruster on a Helm's ship.
- **Seen to fail:** 1 of 1 fault caught (`tools/fault.py`): with the tick taking the last of a drift off for nothing on every axis (the `Autopilot.atRest` line gone), the ship still gets there but its thrusters spend only 1,807 FE, the wanted speed carrying it with them shut.
- Docs: `docs/design/ships-and-stations.md`, CC item 2 PR G's tests, names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
