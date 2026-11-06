# Testing

The rules are in `CLAUDE.md`, "Testing". GameTests, their harness and their traps are in the `gametest` skill (`.claude/skills/gametest/SKILL.md`); in-game checks in the `client-test` skill. Moved from `CLAUDE.md` on 2026-11-06.

## Unit tests
- **Unit tests** (`src/test/java`, JUnit 5 through MDG's `unitTest`, game classes on the classpath).
- **`./gradlew fastTest`** runs the unit tests that do not need the game in about 5 s, for the inner loop. `./gradlew test` (in `build` and on CI) stays the full run; one test costs 20 s there because the game boots. A test that needs the game goes on the exclude list in `build.gradle`.

## CI
- **CI:** `.github/workflows/build.yml` is the full set for every code push to `main`: build + unit tests, GameTests, the restart tests and a datagen up-to-date check. The forge has no runner yet, so run it with `tools/ci-local.sh [--no-restart] [COMMIT]`, which reads its restart list from that file. `.github/workflows/chunk-delay.yml` ran both suites with slow chunks weekly; by hand that is `tools/gametest.sh --chunk-delay 40 main|aero`.
