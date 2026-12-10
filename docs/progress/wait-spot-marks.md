## Tests: wait-spot marks in the GameTest harness (wait-spot-marks)

2026-12-10, a test helper under the owner's standing yes: the idea raised by catchup-spots, given a go by the session that spawned it.

## What was built
- `gametest/WaitSpots` (harness): every area `TestAreas` forces is written down as held, and a test writes down each spot whose chunk it waits on to load or checks is not loaded (`WaitSpots.waitsOn`). A test that writes a spot within 64 blocks along x and z of another test's spot in the same level and batch, where either is waited on, fails at once, naming both ("a wait-spot clash in one batch: ..."), whichever ran first. Two held areas never clash (`GameTestSpotsTest` keeps cleared cubes apart). The spots are forgotten as each batch starts (`GameTestBatchChunkMixin`, beside its release of the batch before's chunks; vanilla splits a big batch into parts that run apart) and as a warm run begins.
- Wired in: the far shell (`LinkReachGameTests.farShell`, so every far shell test), the outbox's far shell (`LinkOutboxGameTests`), the place a jump never visited (`JumpCheckGameTests`), the catch-up landings whose wait is timed (`BlackHoleCatchUpGameTests`), and the other tests that check a chunk is not loaded: `HelperSteeringGameTests` (the far chunk), `FarCableRunGameTests` (the chest), `FarRowsFollowGameTests` (the row and its last place), `RelayGameTests` (the unloaded row), `TetherGameTests` (the gone anchor). `HelperShipGameTests`' plot chunk is left out: it is in the ship's plot space, not the world's.
- `CatchUpSpots` keeps only its near half (any two spots 32 blocks apart, decks meeting); its waiting half moved here. A catch-up landing nobody times is written down as held, since the catch-up holds it loaded while it waits.
- Real clashes found: none in the main suite as it stands (all 2353 tests passed with the marks in); the two known ones were already fixed by spots-far-shells and catchup-spots.

## Tests
- `WaitSpotsTest` (unit): a spot waited on clashes within 64 of another test's spot either way round and names both; 65 off is clear; held areas, a test's own spots and another level never clash; a batch's start forgets the spots. `CatchUpSpotsTest` keeps the near half.
- Faults (`tools/fault.py`): unit, 4 of 4 caught (the level ignored, the waiting rule off, a test's own spots counted, the reach 32); GameTest, 2 of 2 caught, each failing on a wait-spot clash naming both tests (the catch-up player test put back on its spot of before 2026-11-30: the circle deck's planned landing within 64 of its area; the outbox's far shell moved beside `aLinkReachesAShellInAnUnloadedChunk`'s area).
- A GameTest-harness change: the restart batches ran once, main 24 of 24 and aero 6 of 6 passed; the whole main suite (2353) and the Aeronautics suite (324) passed with the marks in.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): spots are compared along x and z (chunks are columns) within 64 blocks, in one level and the running part of a batch; held areas are marked by `TestAreas` itself, so a test waits on a spot clear of every area of its batch, not only of other waiting tests.
- Decided alone (tools, tests and debug aids): the plot-space chunk of `HelperShipGameTests` is not marked.

Not seen in a client: no player text.
