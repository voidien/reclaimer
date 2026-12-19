## Tools: gametest-spot, hand out and hold a free GameTest spot across worktrees (2026-12-19, gametest-spot)

The owner's Build it on `n1218k-idea-gametest-spot-reserve` (two parallel builders had picked the same five spots, found only when their branches met).
- `tools/gametest_spot.py [COUNT] [--for TEXT]` prints the lowest multiple of 1,000 from 1,524,000 up with no number of 10,000 or more written within 500 of it in origin/main's GameTest sources, in what any live worktree adds (commits, unsaved edits, new files), in what any unmerged branch adds, or among the held spots, and holds it for 3 days (or until origin/main uses it) in `gametest-spots.tsv` in the shared git folder, under a lock. `--list`, `--release X`, `--dry-run`.
- Reading only each worktree's own changes keeps it to about 4 s over 289 worktrees; reading every file of every tree took 2 minutes.
- `tools/verify.sh` runs its test when it changes, and the GitHub workflow's tool tests step always; the `test_gametest` pattern that would also have matched it now names `test_gametest.sh`.
- `docs/debug-commands.md`: a task row and a script row. The `gametest` skill's "Coordinates" line points at it.

Tests: `tools/test_gametest_spot.py`, 9 cases (main, a worktree's unsaved edit and new file, an unmerged branch, holding and release, dry run, expiry and main taking it over, the margin, the shared file). Faults: 4 in `~/Projects/reclaimer-audit/solo-1219b/gametest-spot/faults.txt`.

Known issues: none. It errs wide and misses spots made by arithmetic; `GameTestSpotsTest` stays the check of one branch.

## Decisions pending (for the owner)
- (n1219b-da-spot-defaults) Decided alone (a tool): spots start at 1,524,000, step 1,000, keep 500 blocks from any written number of 10,000 or more, and are held 3 days. Yours to undo.
