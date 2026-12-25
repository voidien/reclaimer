## 2026-12-25: the look check hides JEI in a worktree whose client never ran (`look-jei-off`)
- **Was:** `LOOK_NOJEI` turned JEI's item list off only in a config file that was there already. In a new worktree it is not, so JEI drew its list over every container: 112 of 142 looks "changed" in the check of 2026-12-25, none of them by the code.
- **Now** `look_start` writes a small file with the list off, JEI fills in the rest, and `look_done` takes it away (`tools/client-test/look_lib.sh`).
- Tests: `tools/test_look_lib.sh`, seen to fail with the old lines.
Client look: 2026-12-25, a worktree with its JEI config moved aside: the Matter Extractor and the hopper match the baseline, with no list drawn.
