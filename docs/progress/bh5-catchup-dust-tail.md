## Black holes Phase 5: a catch-up's dust looks follow its straight tail (2026-11-29)
- **What changed:** the catch-up (`ShipCatchUp`, switch `ships.catchUpOrbits`, still off) freezes a vessel whose path runs through dust while cloud drag is on (n1129j-catchup-dust), looking at 32 points along it. Past the reach, the looks followed the conic on, bent by a pull that is not there, rather than the straight line the vessel goes on in (the wake's review, finding 8). `OrbitPath.at(hole, start, path, second)` gives where a path is at a second: on its conic, then on its straight tail from the exit (its second found from the tail's length at its speed); the dust looks use it.
- **Tests:** `OrbitPathWalkTest.aPathIsOnItsConicTillItLeavesTheReachThenOnItsStraightTail`: an unbound orbit is on its conic before it leaves the reach, on the straight line from its exit after (where the conic, bent on, is not), at the path's end at its end, and one that starts outside the reach is on its straight line from the first second. The one-line use in `ShipCatchUp` has no test of its own: a GameTest would need a dust cloud on a straight tail and off the conic, which the noise does not place on demand.
- **Fault checks (`tools/fault.py`):** to run before the ship.

## Decisions pending (for the owner)
- None.
