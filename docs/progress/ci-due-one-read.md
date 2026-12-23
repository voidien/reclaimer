## 2026-12-22: The CI count reads a file once, not once for every changed line (`ci-due-one-read`)
- `tools/ci_due.py` started git for every changed line of `src/main`, also for a file it had read before. A branch with the 3D models (75,000 lines) took over six minutes to land, and each landing after it reads that merge again: the 43 branches of the first stack of 2026-12-22 would have started git about 4.8 million times.
- It now reads a file only when a changed Java line has a word that means saved data, and once for each side. The same question about `models-entities` takes 0.3 s.
- The answers are the same: `hits()` old and new agree on 95 real merges (the last 60 of `main`, and the stack's branches the old code reads in reasonable time).
- Tests: `test_a_big_change_starts_git_a_few_times_not_once_a_line` counts the git starts.
- Seen to fail: 3 of 3. Reading the file at every save word (420 starts, the limit is 80); reading it for every line (827 starts); not leaving out the client-sync methods (their own tests too).
- Not seen in a client: a tool.
- Known issues: none.
