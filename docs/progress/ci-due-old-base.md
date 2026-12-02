## Fix: the full-CI line counts from main's run for a branch made before it (2026-12-02)
- **What was wrong:** `tools/ci_due.py` took any branch whose `HANDOFF.md` named a different last run than main's for a branch that records a run (`tools/ci_reset.py`), and said "this merge records the run on HASH; N of 10 game-code merges since" without looking for saved data, chunk handling or a restart test. A branch made before main recorded a newer run still names the older one, so on 2026-12-02 six of top29's eight landings read "13 of 10" to "16 of 10 ... not due" (from 83424b918 or 518456a80, not main's 6eb95d4dc). `--status` read main alone and was right (6 of 10, due by 10:29 for `debug-randomtick`'s `LevelChunk`), so no run was missed.
- **What changed:** `line_for` now takes the branch's named run as its own only when it differs from the one named where the branch left main (the merge base, which `--land` already has). Otherwise the line counts from main's run, as for any branch.
- **Tests:** `tools/test_ci_due.py`: `a_branch_from_before_the_last_run_counts_from_mains_run`, a branch made before main records a newer run, with one game-code change, reads "4 of 10" and not "records the run". It failed on the old code with the very line top29 printed ("this merge records the run on ...; 6 of 10 game-code merges since").
- **Faults (`tools/fault.py`, 2 of 2 caught):**
  - The merge-base check never taken: the new test, "'records the run' unexpectedly found".
  - The fork taken as the branch's own head (so no branch ever records a run): `a_branch_that_records_a_full_run_says_the_count_since_that_run`.
- Not seen in a client: a tool's output only, no player text.

## Decisions pending (for the owner)
- None.
