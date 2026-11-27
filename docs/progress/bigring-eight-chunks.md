## bigring-eight-chunks: the big ring scene waits for eight chunks (2026-11-27)

Row `n1127d-bigring-eight-chunks` on the Running Decisions page, the owner's answer of 2026-11-27 ("Build it"), from the
known-issues sweep (`ki-sweep-1127c`).

- **What was so:** `/void_reclaimer scene bigring` waited for six chunks each way (`SceneArrival.BIG_RING_RADIUS`), enough for
  the ring's wall (81 blocks out) but not for its bounding box as it turns: 127 blocks out with a vessel docked, and Sable
  unloads a ship whose box reaches a chunk that is not loaded. The scene's GameTest had found this and forced eight itself.
- **Now:** `BIG_RING_RADIUS` is 8 (128 blocks), and the GameTest forces `SceneArrival.BIG_RING_RADIUS`, so the two cannot drift
  apart. `SceneArrival.BIG_RING_BOX` (127) holds the measured number.
- **Test:** `SceneArrivalTest.theBigRingWaitsForMoreChunksThanTheOthers` now asks that the chunks waited for reach past the box;
  `RingSceneGameTests.theBigRingSceneIsAssembledWholeUnderTheRaisedCapAndTurnsAtItsOwnSpin` runs on the scene's own number.
- **Known issue kept** (`docs/known-issues.md`): a player whose simulation distance is under eight chunks still loses the ring;
  the line says what changed.

Faults caught: 1 of 1 (`BIG_RING_RADIUS` back to 6: "the big ring's box at its widest (127 blocks out) reaches past the 6 chunks waited for: Sable unloads the ring as it turns").

Not seen in a client: a debug scene's wait, a number; the scene's GameTest builds the ring with exactly the chunks the scene
now waits for.
