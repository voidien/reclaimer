## Tools: `heavy.sh --checks` runs compile and fastTest in the light lane first (2026-12-16, checks-light-first)
- **Why:** the owner's "Build it" on n1215l-idea-checks-light-first: a branch waited behind three ships in the heavy queue before its compile and fastTest ran, so a compile error showed only after the wait.
- **What changed:** `tools/heavy.sh --checks [FAULTS]` now runs `./gradlew compileTestJava fastTest -q` through `tools/light.sh` before it takes a ticket; a failure there queues nothing and exits with its status ("failed in the light lane (status N); nothing was queued"). The heavy hold runs only `tools/fault.py --file FAULTS` (when given) and `tools/verify.sh`. `VR_CHECKS_PRINT=1` prints the light step as `light: ...` before the held steps. The usage, `docs/debug-commands.md`'s two rows and the builder agent's line say so.
- **Not reused:** `tools/ship.sh --precheck` runs fastTest in the light lane too, but it also commits, checks the note and merges main, which `--checks` must not do, so `--checks` calls `tools/light.sh` directly.
- **Tests:** `tools/test_heavy.sh`: the print shows the light step; a passing run runs gradlew outside the hold (the stand-in notes `held` inside it) and the batch holds no compile step; a failing compile exits with its status, queues no job and says so; with the light lock held, the step waits on it. Seen to fail: 6 of 6 faults caught (the light step dropped, run outside the light lane, a failure let through, its status lost, the print, a compile step left in the batch).
- Not seen in a client: a tool change.
- Closes: n1215l-idea-checks-light-first

## Decisions pending (for the owner)
- (n1216a-da-checks-light-direct) Decided alone: `--checks` calls `tools/light.sh` itself, not `tools/ship.sh --precheck`: the precheck commits and merges main, which a check run must not do.
- (n1216a-da-checks-light-status) Decided alone: a failed light step exits with gradle's own status and queues nothing, as a failed batch step passes its status: a caller tells a compile failure from a refusal (2).
- (n1216a-da-checks-light-print) Decided alone: `VR_CHECKS_PRINT=1` prints the light step as a first line `light: ./gradlew ...`, then the held steps: one print shows both lanes, for the test.
