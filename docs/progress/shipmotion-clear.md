## `ShipMotion` forgets ships it no longer sees (i055)

- **What changed.** `body/ShipMotion` kept a gone ship's last poses for the whole session. `watch`, which each body runs
  every tick, now first drops every ship not seen within the 20-tick window (`forget`). Nothing reads poses that old, so
  speeds, spin and `history` are as before; only the map shrinks. It runs every tick and not at a world unload, so it
  needs no event and is the same on both sides.
- **A second case it closes.** The map is one per side for the session, keyed by ship id with game ticks. Poses from a
  world left in this session whose game time was ahead of the next world's are dropped at once: before, a ship with the
  same id there would have been measured against them.
- **Tests:** `ShipMotionTest.aShipNotSeenForTheWindowIsForgotten` (kept through 20 ticks, dropped at 21, the ship still
  near keeps its history) and `aShipSeenInAnotherWorldsFutureIsForgotten`. Both seen to fail with `forget` cut down to
  empty entries only. `aBodyKeepsTrackOfAShipBeforeTouchingIt` and four spin tests pass with it.
- **Not tested:** that `watch` calls `forget`; it needs Sable's lookup, so no unit test reaches it, and the server's map
  is shared by a whole GameTest run.
