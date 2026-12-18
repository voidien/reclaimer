## Held bodies: climbing a ladder aboard a ship sounds (2026-12-17)

Known issue L38 (its sound half): a held body (a player or a mob) climbing a ladder in a ship's or station's frame made no sound: `Holds.fallAndStep` played steps only on the ground, and counted only the move across the floor.

- `Holds.fallAndStep`: a held body off the ground that `climbing` says climbs counts its move along its frame's up as steps, and plays the ladder's step sound at its feet once a block, as vanilla's climbers do; the ground's steps share the same `step` helper. Sound only: no move, saved data or packet changes.
- GameTest `HeldPlayerGameTests.aHeldMobClimbsALadderInItsFrame` (its own batch) now also counts the ladder step sounds near the pig (`PlayLevelSoundEvent.AtPosition`), one or more; the fault (no climb step) caught (`tools/ship.sh --faults`).
- L38 narrowed: the climb pose is still missing.

Tests: `HeldPlayerGameTests.aHeldMobClimbsALadderInItsFrame` (extended).

Not seen in a client: a sound; it goes in the stretch's batch client look.

## Decisions pending
- None.
