## Tests: the armed-guest catch-up GameTest reads the deck's speed before the catch-up starts (2026-11-30)
- **What changed:** `BlackHoleCatchUpGameTests.anArmedGuestInADecksHullIsCaughtUpWithIt` crashed the whole GameTest server once (in w13's verify on top of 590618e8a): `NullPointerException: Cannot read field "x" because "vec" is null` at its `speed(flight.deck).subtract(before[0])`. The deck's speed before the catch-up was read only by the test's tick hook, and only while the deck had no catch-up yet; the hook runs before the test's steps in a tick, so a catch-up done by the end of the tick the step started it in (`ShipCatchUp.onServerTick`, `ServerTickEvent.Post`) left it no tick to read in, and a step that throws anything but an assertion takes the server down. The step now reads the speed itself just before it starts the catch-up; the hook still reads it again on each later tick before the catch-up, as before.
- **Tests:** test-only; the GameTest itself is the check (its assertions are unchanged).

## Decisions pending (for the owner)
- None.
