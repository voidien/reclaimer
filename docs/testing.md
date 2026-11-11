# Testing

The rules are in `CLAUDE.md`, "Testing". GameTests, their harness and their traps are in the `gametest` skill (`.claude/skills/gametest/SKILL.md`); in-game checks in the `client-test` skill. Moved from `CLAUDE.md` on 2026-11-06.

## Unit tests
- **Unit tests** (`src/test/java`, JUnit 5 through MDG's `unitTest`, game classes on the classpath).
- **`./gradlew fastTest`** runs the unit tests that do not need the game in about 5 s, for the inner loop. `./gradlew test` (in `build` and on CI) stays the full run; one test costs 20 s there because the game boots. A test that needs the game goes on the exclude list in `build.gradle`.

## CI
- **Warm GameTest server (iterating only; owner, 2026-11-11):** `tools/gametest-warm.sh start|run|stop [main|aero] [filter]` keeps one GameTest server up and runs a filter's tests on request, swapping changed method bodies in first (`WarmRuns`, `GameTestWarmMixin`, `-PgametestWarm`). Measured on the Omen on 2026-11-11: start 13 s; `MassPullGameTests` (3 tests) 1.5 s warm against about 30 s cold; with a one-class swap 3 to 5 s; `StationGameTests` (28 tests) 6 s; the whole main suite 149 s, the same as cold. What it does not reset, and the three tests that fail on a second warm run, are in the `gametest` skill. It never gates a merge: `tools/verify.sh`, `tools/ship.sh`, `tools/fault.py` and CI start a fresh server.
- **CI:** `.github/workflows/build.yml` is the full set for `main`, run after every fifth code merge (on the T14 while it is online; owner 2026-11-08, it was every third): build + unit tests, GameTests, the restart tests and a datagen up-to-date check. The forge has no runner yet, so run it with `tools/ci-local.sh [--no-restart] [COMMIT]`, which reads its restart list from that file. `.github/workflows/chunk-delay.yml` ran both suites with slow chunks weekly; by hand that is `tools/gametest.sh --chunk-delay 40 main|aero`. A suite with real chunk saves, as CI runs it, is `tools/gametest.sh --chunk-saves main|aero`; a bare `./gradlew` run with `-PgametestChunkSaves` skips the script's cleanup and keeps the last run's dropped items.

## Fault checks (moved from `HANDOFF.md`, 2026-11-06)
A fault check is its own step. Read that the test failed before you commit or write that it did. Three tests this run passed with the fault in place, for reasons nobody would have guessed: an engine with no shaft stood still whatever the rule said, a shell flown out of the loaded chunks read as broken, and a speed held down by an opposite engine hid an uncapped key.
