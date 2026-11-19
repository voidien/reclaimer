## The GameTest watchdog counts from the JVM's start and stamps its dump (2026-11-19)
A known issue from i031 (2026-11-12): the watchdog's clock started when the mod loaded, 15 to 20 s after the JVM, and its dump had no time on it, so it could not be set against the log's lines.

- `gametest/GameTestWatchdog` counts its limit from the JVM's start (`RuntimeMXBean.getStartTime`, through the pure `startNanos`; a start the runtime can't give, or one later than now, counts from now, as before).
- The dump's first line says when it fired and when the JVM began, as `HH:mm:ss` in the log's own clock: `VR_WATCHDOG at 13:45:12: the GameTest server ran 1200 s (since the JVM began at 13:25:09) without ending; thread dump, then halt` (`header`). `tools/gametest.sh` still finds it by `VR_WATCHDOG`.
- Tests: `GameTestWatchdogTest.theClockStartsWhenTheJvmBeganNotWhenTheModLoaded`, `aJvmThatBeganTwentySecondsAgoHasFiveLeftOfTwentyFive`, `theDumpSaysWhenItFiredAndWhenTheJvmBegan`.
- Docs: `docs/testing.md` ("A GameTest server ends itself"); the watchdog's line in `docs/known-issues.md` is deleted.
- Also a new known issue, in the Earth area of `docs/known-issues.md`: a healed sector already gets vanilla rain, thunder and lightning's fire whenever the overworld storms. Found by a throwaway GameTest for the Lightning Calls page (row `n1119h-light-vanilla`, which asks whether to switch it off); nothing about it is changed here.
- Seen in a run: `tools/heavy.sh ./gradlew runGameTestServer -PgametestMaxSeconds=25` printed `VR_WATCHDOG at 13:45:49: the GameTest server ran 25 s (since the JVM began at 13:45:24) without ending; thread dump, then halt`, then 470 stack lines, and ended with status 124 and no JVM left: 25 s after the JVM began, where before it was 25 s after the mod loaded.
- Not seen in a client: a tools-only change to the GameTest server.

Seen to fail (`tools/fault.py`, unit `*GameTestWatchdogTest`, 3 of 3 caught): `startNanos` counting from now whatever the JVM's start (2 tests failed); a start in the future taken as given (1); the header giving the time it fired for the JVM's start (1).
