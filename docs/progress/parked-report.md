## Tools: `tools/parked_report.py` lists the branches that never reached main (parked-report)
- `python3 tools/parked_report.py [--worktrees] [--md OUT.md]`, read only, about 10 s. For every branch not merged into origin/main, local or on the forge, oldest first, it shows the branch's age, commits ahead and behind, its worktree, whether it still merges cleanly (naming the clashing files), `kept` when docs/machine.md keeps it on purpose, and its note's heading with up to two lines that say what is left. Then it counts the worktrees: pool, with work, and finished. `--worktrees` prints a `git worktree remove` line for each finished one; the tool removes nothing.
- First run (2026-12-15): 40 branches not on main (9 kept on purpose); 279 worktrees, 192 of them finished.
- Tests: `tools/test_parked_report.py` (a scratch repo with a forge: merged, parked, clashing, forge-only kept and both-places branches; finished, dirty, pool and branch worktrees; nothing changed). 6 of 6 faults caught. On light.sh's list.
- Not seen in a client: a tool only.

## Decisions pending (for the owner)
- Decided alone, yours to undo (n1215m-da-parked-report): it only reports; removing finished worktrees, or landing or dropping a parked branch, stays the owner's call. Pool worktrees w2 to w72, the primary and the CI checkouts are never called finished.
