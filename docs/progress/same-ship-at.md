## Ships: one checked helper for "the same ship is still at this place" (2026-12-10, `same-ship-at`)
- `Ships.sameShipAt(level, pos, ship)` (the owner's "Build it" on `n1209n-idea-same-ship-at`): whether ship `ship` is still the one at `pos`, on either side; false for a null id, a place in the normal world and a removed ship's lingering plot. A removed ship's plot is reused by the next ship made, and the bare comparison met that three times (the Helm seat, the far-list row, the drone's link).
- Moved onto it, with no change in what they do: `HelmSeat.onItsVessel`, `Relays.canCheck`, the two `CCEventBridge` queues of a ship's Jump Drives and Helms, `GhostSync` and two checks in `Ghosts`.
- `SameShipAtLintTest` reads `src/main/java` and refuses a kept id compared with `Ships.idAt` (`x.equals(Ships.idAt(...))`, `Ships.idAt(...).equals(x)`, `Objects.equals`) anywhere but `ship/Ships.java`; its first test pins each form and two that pass. It does not catch a comparison through a `shipAt` result kept in a variable (`now.getUniqueId().equals(ship)`): that form also compares two ships met in a crash or a pull, which are not this check.
- Fault checks (`tools/fault.py`): see the PR body.

## Decisions pending (for the owner)
- None.
