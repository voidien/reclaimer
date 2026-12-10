## Tests: the ring arrival test waits for slow chunk loading (2026-12-10, `ring-arrival-wait`)
- Red main: GitHub's run 48487999907 on 99c3e0a5f failed `RingSceneGameTests.theSceneCommandMovesThePlayerFirstAndBuildsOnceTheChunksAreLoaded` ("the ring was built (201 server ticks...) while chunks round it were not loaded"), and `aRingBuiltWhereNoOneStandsDocksAndTurnsOnceItIsLoaded` after it (6 ships: the first test's ring left behind).
- Root cause: on GitHub's runner the 49 chunks round the ring took over `SceneArrival.MOST_TICKS` (200) to load, so the scene gave up and built anyway, as designed. The test checks the arrival, and was racing the machine's chunk-loading speed (the third red of this test: the Omen's 2c3e825a1 and 669b8e978 were other causes, both fixed).
- Fix: `SceneArrival.longestWaitForTests(ticks)`, a test-only longest wait, set back at `SceneArrival.clear` (server stop, or a test done); the arrival test waits up to 600 ticks and sets it back in its `finally`; its timeout 700 to 1300 ticks. Players still wait 200.
- Not seen in a client: test only.

## Decisions pending (for the owner)
- None.
