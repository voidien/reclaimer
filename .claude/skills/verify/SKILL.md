---
name: verify
description: Run Void Reclaimer's checks before a push, and confirm a change works. Use before every push, and when asked to verify a change.
---

Run `tools/verify.sh` from `/home/void/Projects/reclaimer-main`, or `tools/verify.sh all` for everything. It picks the build, GameTests, datagen and tool tests from what the branch changed, by the same rules as CI, and prints one line per check. Run it in the background: it takes about 2 minutes for a gameplay change. While it runs, an agent waiting on a heavy job polls with --wait at most 240 s at a time instead of waiting idle for a notification (`tools/heavy.sh --wait LOGFILE [SECONDS]` in the foreground with the Bash tool's timeout at 300000 ms, `docs/machine.md`).

While a change is still being written, use `tools/verify.sh quick` (everything but the GameTests; it never counts as a pass) and the GameTests of its own area (`tools/gametest.sh main FILTER`). The full run comes once, before landing, or once on the top branch of a stack.

The GameTests run last, and only when every other check passed. If a check fails, read the log it names and fix the cause. A flaky test gets a root-cause fix, never a rerun. If `runData` changed `src/generated`, commit that.

A run only counts when the tree is clean: `tools/verify.sh` records the commit as verified only if `git status` shows nothing changed under `src`, `tools`, `.github`, `build.gradle` or `gradle.properties`. A tree edited while its verify runs (an edit for the next test, a fault left in, a file saved by hand) passes with no stamp, and `tools/ship.sh` or `tools/land.sh` then stops with "has not passed tools/verify.sh here" after the whole run. Never edit in a worktree whose ship or verify is running: use another one (2026-11-25, a 14-minute verify lost).

A pass started and ended on a clean, committed tree, with no file written during it, also records that tree (`tools/verified_tree.sh`), and the next `tools/ship.sh` of the same merged tree (main unmoved) skips its verify with one line saying so; a commit or edit during the run voids it, and `SHIP_VERIFY_ALWAYS=1` forces the verify (n1203s-ship-skip-verified).

For a change a player sees, tests are not enough: `tools/client-test/quick.sh start`, then `swap` and `photo NAME` to look at it. The `client-test` skill has the rest.
