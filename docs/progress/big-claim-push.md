## A parked big body deeper in a world block than one push is pushed once by its claim (2026-11-15, tests only)
- Closes the known issue of "Held bodies: a body deeper in a world block than one push is pushed once by its claim": "The parked big body's path (`bigSweep`) has the same change with no test of its own: the shared GameTest covers the single box only."
- `HeldPlayerGameTests.aParkedBigBodyDeeperInAWorldBlockThanOnePushIsPushedOneTicksPushByItsClaim` (main suite, batch `held_big_world_push_deep`, at 339,600 / 3,000): a Shuttle parked on a flat 17 x 17 deck rests with its nacelles 0.4 past the deck's front edge (they end 2.1 ahead of its feet, as `aParkedShuttleRestsAndStopsOnItsOwnBoxes` measures). Stone is then set in the world there, three blocks wide and two high under each nacelle, deeper than one tick's push (`BodyBoxes.MOST_PUSH`, 0.25). A claim one push back out, what its client does, is taken as it came, with nothing sent back.
- **Seen to fail:** 1 of 1 fault caught (`tools/fault.py`, cold): `bigSweep` taking a parked body's world-block push even under a claim (`if (!world.isEmpty() && !claim)` made `if (!world.isEmpty())`): "a claim one push (0.25) out ended 0.1500 off, 1 sent back; 1 corrections".
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
