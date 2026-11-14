## 2026-11-14: the full CI's merge counter is counted again at the landing (ci-counter-race)

- **The race:** the T14's 824ce6dc and the Omen's 7a4cd620 both counted "Code merges since: 9" from the same main
  (2b6c6f51), minutes apart. Git merges two identical changes cleanly, so main said 9 where the true count was 10, and
  `tools/ship.sh` said "9 of 10, not due" on the tenth merge.
- **The fix:** `tools/land.sh` asks `tools/ci_due.py --land TREE HEAD origin/main` after it fetches main and makes the merge
  tree. The count in the merge becomes main's at the landing plus the branch's own step (its counter less its merge base's);
  a branch that did not move the count, or set it back to 0, is merged as git merged it. The tree is rewritten in a
  throwaway index, so no worktree is touched. When the count changes, the landing prints the full CI line again ("Full CI:
  due now: 10 of 10 game-code merges. Counted again at the landing: main moved to 9 during the checks, so 9 became 10."),
  and `tools/ship.sh` prints that line instead of its own.
- **Tests:** four in `tools/test_ci_due.py` (two landings from one main, a recount that makes the CI due, a main that did not
  count, a reset) and one in `tools/test_land.sh` (two branches landed from one main end at 5, with both branches' files).
  Each was broken on purpose and caught (the recount set to the branch's own number; the call taken out of `land.sh`).
- **The full CI on ea20218e** ran on the Omen because the true count was 10.
- **Full CI #7 on ea20218e: green in 927 s** (2026-11-14 12:07, on the Omen): build, tools, GameTests (193 s), datagen,
  Aeronautics, the bench (all 43 ships 1.99 ms a tick, under the baseline's 3.35) and 33 restart tests in 2 lanes (596 s).
  The counter goes back to 0.
