## Tests: a scene's arrival grace is no longer cut short by its longest wait (2026-12-09, scene-grace-not-cut)
- Red main: the full CI of 669b8e978 (lane 1) failed `RingSceneGameTests.theSceneCommandMovesThePlayerFirstAndBuildsOnceTheChunksAreLoaded`: "the ring was built 25 server ticks after its chunks loaded, not 80 (201 server ticks ... since the command)".
- Root cause: `SceneArrival` gives up waiting after `MOST_TICKS` (200) and builds anyway, and it counted the grace's ticks (`GRACE_TICKS`, 80, for the old ships to come back) as waiting. Under the CI's load the chunks took about 176 ticks to load, so the wait ran out 25 ticks into the grace: the scene was built before the ships already there could come back, the bug the grace is there for (two rings and eight clamps). The test's own clock (12-08, ring-arrival-clock) said so exactly: 201 ticks.
- Fix: `afterGrace` returns a `Grace` that says whether the tick just asked saw the chunks loaded; such a tick is a tick of the grace and does not count toward the longest wait. A tick with the chunks gone counts again, so a scene whose chunks flicker away still gives up in the end.
- Test: `SceneArrivalTest.chunksThatLoadLateStillGetTheirWholeGraceBeforeTheLongestWaitRunsOut` (chunks loaded 180 ticks after the command; built at the end of the grace, nothing gave up). Fault (the grace counted again) caught: "expected: <259> but was: <201>", the CI's own 201.
- Not seen in a client: nothing a player sees changes (a debug scene's timing).

## Decisions pending (for the owner)
- None.
