## The warm server resets what a stop resets (2026-11-11)

The owner's yes on the "Stretch Calls 11-11" page: make the three tests that failed on a second warm run pass. All three do, and both whole suites now pass run after run on one warm server (main twice, 149 s and 133 s; aero three times; before, aero failed four tests on its second run).

- **Per-session state:** as each warm run begins, `WarmRuns.reset` calls every listener of the server's stop in the mod (the 15 classes in `WarmRuns.SESSION_STATE`: `Outboxes`, `Links`, `Stations`, `ShipCrash` and the rest) with an event made on the spot. The event is never posted, so Sable and Create hear of no stop. `WarmRunsTest.everyListenerOfTheServersStopIsResetBetweenWarmRuns` fails when a class gains such a listener and is not listed. This is what `anOutboxLoadsTheChunkItsShellIsIn` needed (`Outboxes.SETTLED`); checked with `tools/fault.py --warm`: without the call the test fails on its second run.
- **Ships left unloaded:** a ship whose chunks unloaded before its run ended was not there to be removed, and Sable brought it back with its chunks in the next run, where it shaded a player (`aShipsHullShadesABodyFromTheSun`, "no sun in the open") or held another test's ship name. `WarmRuns` now marks each ship with the run it was first seen in and removes one from an earlier run as soon as it is back. `aShipsHullShadesABodyFromTheSun` also removes its hull at its end, as every ship test should.
- **`factory_run_assembly`** failed for a reason of its own: a flag in its generator's closure, set once for the server. The run now clears it when it starts.
- No production code changed: `WarmRuns`, its mixin's one call, two tests and the docs (`gametest` skill, `docs/testing.md`, `docs/debug-commands.md`).

## Known issues: the warm GameTest server (2026-11-11)

- A ship from an earlier run can be in the world for one tick before it is removed; a test that looks for ships in that tick could see it. Not seen in seven whole-suite runs.
- Statics with no stop listener, saved level data and a test's own statics are still not reset. A warm failure is still confirmed cold.

## Space Ball: a plan (2026-11-11)

The owner's "Yes, plan it" ("Just a small test toy and debug tool"): the plan is at the end of `docs/design/plans.md`, in three steps (the entity, `debug ball`, GameTests). Nothing is built.

## Decisions pending (for the owner)

- **The ThinkPad T14's next work:** on the "Stretch Calls 11-11" page both "the CC track" and "the workshop addons" were ticked; which comes first? Default: the CC track first (CC is a main pillar), the workshop addons after.
- **Space Ball:** creative and commands only, no recipe, and no weight on a vessel it lands on, unless you say otherwise.

## Ideas for the owner

- **Reset hooks for test statics:** `AeronauticsGameTests.EARLIER_RUNS_CLEARED` and the factory runs' flags are per-JVM state inside tests. A small `WarmRuns.onBegin(Runnable)` that tests register with would reset them in one place. Why: the next test that keeps a static will fail warm in the same puzzling way.
- **`tools/gametest-warm.sh run SUITE FILTER --twice`:** run a filter twice in a row and say which tests passed once and failed the second time. Why: that is exactly how the three leftovers here were found, by hand.
