## Test helpers that run a body pass only when the body says so (i015, 2026-11-13)
- The approved idea (i015): a helper that ran a test body and then passed the test (`.thenExecute(body).thenSucceed()`) passed as soon as the body returned. A body that waits for anything (a sequence, a delay) passed before its later checks ran, so it proved nothing; an early pump test passed under both of its faults that way.
- The two helpers that did it now hand the body a `done` that clears the test's blocks away and passes the test, and never pass it themselves:
  - `ClimateShieldGameTests.raised` (a pylon raised from the test pack's shape; three tests);
  - `MonolithGameTests.villageAt` (a raised Monolith with its village; six tests), through a small `VillageTest` interface, since a body now takes three arguments.
- A body that forgets `done` times out, so it fails instead of passing. Every body today checks everything before it returns, so each calls `done.run()` at its end, after any `finally` that puts the world back.
- The other helpers that run a body (`NaniteGameTests.inLoadedArea`, `LinkReachGameTests.farShell`, `LinkSignalGameTests.linked`) already leave passing to the body.
- The rule is in the `gametest` skill's list of traps. The i015 line leaves `docs/approved-ideas.md`.
- Fault check: a body whose last check waits two ticks and fails now fails the test (`aPylonTakesItsCellsThroughAnyStone`, `fault.py` exit 0).

## Decisions pending (for the owner)
None.
