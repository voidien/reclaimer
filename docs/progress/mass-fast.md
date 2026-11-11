## Fix: a gravity drive cut out at 30 blocks a second (2026-11-11)
- The "odd reading" of G4 part two, explained: a vessel's own fields are placed once a tick, and its blocks move every physics step, so the fields trail it by up to a tick. At 30 blocks a second (the ships' speed limit) that is a block and a half, and a deck's mass blocks fell out of their own deck field: `MassPull.pushed` read zero from the tick the speed passed 30.0. Under the default limit it only showed at the limit itself, where nothing more could be gained anyway; with `ships` speed limit raised, a drive would have stopped at 30.
- `MassPull` now reads a vessel's own fields where the block stood when they were placed (`lag`), and every other field where the block is now.
- `MassPullGameTests.aFastVesselDoesNotOutrunItsOwnField` now flies for 70 ticks through the limit (it passed 63 of 70 ticks before the fix).  Fault caught: the lag ignored.

## Known issues
- A turn within the tick is not made up for: a vessel spinning very fast reads its own field a tick's turn off.
- Held bodies and mobs aboard a fast vessel read its fields the same once-a-tick way; that is their own code (`space/hold`) and was not looked at here.
