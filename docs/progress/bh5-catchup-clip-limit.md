## Black holes Phase 5: a catch-up that meets the level's top or bottom stops there (2026-11-29)
- **What changed:** a catch-up path (`ShipCatchUp`, switch `ships.catchUpOrbits`, still off) that met the level's top or bottom stopped its middle at it (`OrbitPath.Fate.CLIPPED`), with half its hull past it, a landing `JumpClear` refuses, so such a vessel always stayed where it woke (the wake's review, finding 8). The limits the path is walked with are now the level's height less how far the hull reaches above and below its middle, a block in, so it stops with its whole hull inside and is moved there, as the owner's n1129k-wake-clipped says ("stops at the limit").
- **Tests:** `BlackHoleCatchUpGameTests.aDeckRisingPastTheTopStopsThereWithItsHullInside`: a deck seven edge radii straight above the hole nearest spawn, going straight up at twice the escape speed there and woken 24,000 ticks behind, is moved, CLIPPED, its hull's top a block under the level's top (and up to a tick of its flight on), still going straight up.
- **Fault checks (`tools/fault.py`):** to run before the ship.

## Decisions pending (for the owner)
- None.
