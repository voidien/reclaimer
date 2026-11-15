## A mob that brakes its fall lands as slowly as it came (2026-11-15, tests only)
- Closes the "`Hold.sweptDown` (a braking mob)" part of the known issue of "Ships: a mob's hard landing pushes the deck too" (2026-11-11): "No test of its own: `Hold.sweptDown` (a braking mob), a `BodyHost`'s mass, and a held slime's real hop". Only the slime's real hop is still untested.
- `HeldPlayerGameTests.aMobThatBrakesItsFallLandsAsSlowlyAsItCame` (batch `held_mob_braking_push`, at 318,800 / 9,000). The deck stands upright, not turned 90° as in the cow test, so a chicken's vanilla braking (its world-Y speed times 0.6 each tick it falls) runs along the field's down. A chicken and then a cow each fall ten blocks onto the deck, begun at 10 b/s (`mobLandsOn`), and the test reads what each posts to `ShipPushedEvent` (`TestEventListeners.SHIP_PUSH_LOG`). The cow must post one landing; the chicken none, or one under half the cow's landing speed.
- **Measured** (cold run): the chicken posted nothing (its landing was under `BODY_LAND_SPEED`); the cow posted one landing at 1.32 blocks a tick (26.5 b/s) with a pushing speed of 0.5. 191 ticks.
- **Seen to fail** (`tools/fault.py`): `Holds` without the cap `speed = Math.min(speed, hold.sweptDown);` failed with "a chicken that braked its fall landed nearly as hard as a cow that did not": the chicken then posted a landing at 1.357 blocks a tick, the cow at 1.319.
- No game code changed.

## Known issues
- None new.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None new.
