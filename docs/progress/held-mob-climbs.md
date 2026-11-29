## A held mob climbs a ladder in its frame (known issue L38, 2026-11-29)
- **What changed:** a mob held to a ship's frame (or the world's) stood at a ladder's foot: only a walking player's move ran the climb (`Holds.climbSweep`). Now a held mob's move does as vanilla's mobs do and as a held player's does: on a ladder standing square to its frame's up (`Holds.climbing`), its speed going in is capped (`HeldWalk.climb`, 0.15 a tick across up and down along it) and its fall forgotten, and after the move, when it walked into something and is on a ladder, its speed up is set to vanilla's 0.2 (`HeldWalk.climbUp`). A held mob has no air drag, so it climbs at 0.2 less its pull, about 0.12 a tick, where vanilla's mob climbs at 0.1176; it does not hold on as a sneaking player does.
- **Left:** no climb sound or pose plays for a held body, and a held spider does not climb walls (known issue L38, narrowed to those).
- **Saved data:** none changed.
- **Where:** `space/hold/Holds` (`travel`, the mob's path).
- **Tests:** GameTest `HeldPlayerGameTests.aHeldMobClimbsALadderInItsFrame`: a pig on a wall-turned deck walking into a pillar climbs the ladder on it at between 0.09 and 0.15 a tick (0.12 read), over 1.5 blocks up by its 25th tick, and stopped it slides down no faster than vanilla's cap, back to the wall and standing. The pig starts beside the ladder and walks in: a pig is 0.9 wide, so one set down at the middle of a ladder's block is inside the ladder's slab (its 3/16 by the wall) and stops at the next ladder up, a hair above the floor (the first run of the test did so). The player's own ladder test (`aHeldPlayerClimbsALadderInItsFrame`) is unchanged.
- **Faults:** 3 of 3 caught: no climb up after the move (the pig stays on the floor), no climb before it, and no cap on the speed going in (both slide down at 0.6 a tick).
- Not seen in a client: nothing a player reads changed.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- None: a bug fix to vanilla's rule, no choice taken.
