## Tools: a GameTest run checks its spots apart before it queues (2026-12-06, fault-spots-first)
- The owner's Build it on row n1205d-idea-fault-spots-first (answered 2026-12-06).
- Closes: n1205d-idea-fault-spots-first
- **What changed:** `tools/spots-first.sh`, called by `tools/heavy.sh` before a job takes its ticket. A GameTest run (`tools/gametest.sh main|aero|restart`, `tools/gametest-warm.sh run`, `tools/fault.py` with a `main`, `aero` or `restart` target) whose GameTest folder differs from where the branch left `origin/main` first runs `GameTestSpotsTest` in the light lane (about 20 s on the Omen, 10 tests); a clash prints the test's failure and the job is not queued. `VR_HEAVY_SPOTS=0` skips it. `tools/verify.sh` runs its test when `heavy.sh` or the script changes; `tools/light.sh` lists the test as light. Listed in `docs/debug-commands.md`.
- **Tests:** `tools/test_spots_first.sh` (28 checks): which commands are checked, the skip when the tests match main (committed, changed and new files each count), a clash and a check that did not run both stop the job, an old result is not shown again, and through `heavy.sh` a clash queues and runs nothing while a pass runs the job. The real light run was tried once in this worktree with a GameTest file touched: 10 tests, exit 0, 21 s.
- **Seen to fail:** `tools/fault.py`, 3 of 3 caught (light lane): heavy.sh ignoring the script's refusal, a new GameTest file not counted as a change, and a `main` fault target not read as a GameTest run.
- Check: none (under 100 lines of script and test logic each).
- Not seen in a client: tools only.

## Decisions pending (for the owner)
- n1206b-da-spots-first-skip: decided alone, yours to undo: the spots check runs only when the GameTest folder differs from where the branch left `origin/main`. Why: main is green, so its spots are apart; a fault run on a branch that adds no GameTest spends no 20 s.
- n1206b-da-spots-first-no-ship: decided alone, yours to undo: a ship or a verify is not checked. Why: its fastTest already runs GameTestSpotsTest before the GameTests, and the check is about runs that boot a GameTest server straight away.
- n1206b-da-spots-first-no-run-refuses: decided alone, yours to undo: when the check cannot run (a compile error), the job is not queued either, with `VR_HEAVY_SPOTS=0` to queue it anyway. Why: that GameTest run would fail on the same compile error after its wait.
