## 2026-12-22: `tools/verify.sh` runs the tool tests side by side (`verify-tools-together`)
- `tools/verify.sh all` ran some 70 tool tests one after another with the heavy lock held: ten of its 25 minutes. They now run four at a time (`VERIFY_JOBS`), before the datagen check and after the GameTests, never beside them. The same tests run.
- A tool test counts by the pass it writes down, so one that fails, or is killed and says nothing, fails the run.
- `tools/verify.sh tools` runs every tool test and nothing else, for a fix of a tool. It never marks a commit as checked: `tools/land.sh` still asks for a whole run.
- `tools/stretch-status.sh` looks at the worktrees eight at a time: 25 seconds became 7 with 349 of them, and its own test 256 seconds became 123. It takes no optional git locks now, so it can't stand in the way of a commit there.
- Tests: `test_verify_order.py` runs the pool with tests that pass, fail first, fail last and are killed, and counts how many run at once. Seen to fail: no limit, a failure not counted, a `tools` run that goes on to mark the commit. The first full `tools/verify.sh tools`: all 74 tool tests passed in 178 seconds on the Omen, beside other work.
- Client look: none needed, tools only.
- Known issues: none.
