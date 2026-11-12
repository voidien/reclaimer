## Rule: only game code counts toward the full CI (owner, 2026-11-12)

The owner's answer of 2026-11-12: a merge that touches only tests (`gametest/`, `gametest_pack`, `src/test`), tools or docs no
longer counts toward the full CI after every fifth merge. `CLAUDE.md` rule 8, `HANDOFF.md` and `docs/testing.md` say so.

## Tests: no two GameTests clear the same blocks (the owner's yes of 2026-11-12)

- **`GameTestSpotsTest`** (a unit test, in `fastTest`) reads every class in `gametest/`, works out the cube each
  `inLoadedArea` and `inEntityTickingArea` call sets to air, and fails with the list when two tests' cubes share a block.
  It reads a `new BlockPos` of numbers, a local or a class constant holding one, and `east`, `offset` and the like on those:
  430 calls today. The 84 others (a method's parameter, a cloud's centre, another class's constant) it leaves out, and a
  second test fails if fewer than 400 are worked out or the ones left out pass a quarter of them, so the net cannot quietly
  catch less.
- **What may share a spot:** tests in batches of different names (they never run together), and restart tests (each runs
  alone on its own world). A helper that several tests call with one constant (`AsteroidGameTests.withRock`) counts as one
  test: those bodies clear, check and clean up within one tick.
- **It found 19 pairs, and 15 tests moved** to their own spots, each by a multiple of 16 blocks so nothing shifts within its
  chunk: eight in `CCPeripheralGameTests`, two in `HullGameTests`,
  and one each in `AsteroidGameTests`, `BackupCoreGameTests`, `MainWreckGameTests`, `MiningLaserGameTests` and
  `SchematicGameTests`. Six of the pairs stood on the very same block. None was failing: most bodies run within one tick, so sharing only bites once a test waits. All 15
  pass at their new spots.
- **Seen to fail:** on the 19 real pairs before the moves, and its own sample with two cubes one block apart, then touching.

## Decisions pending (for the owner)
- **Full CI every tenth game-code merge instead of every fifth?** The owner asked on 2026-11-12 whether the number can go past 5.
  My recommendation was 10, with a full run forced by any merge that touches saved data, chunk handling or a restart test
  (nine full runs in the last stretch found nothing; both colliding tests were caught by the local verify). Not answered yet:
  it stays at five until the owner says a number.
