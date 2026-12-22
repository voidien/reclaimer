## Tools: land-issue-list, a landing rebuilds the known-issues list (2026-12-21, land-issue-list)

- CI went red on 0b742a85e: `docs/known-issues.md` said 178 open where its files make 177. Two branches that had each fixed an issue changed the count line to the same number, so git merged them without a conflict and nothing looked at the list again: `tools/land.sh` makes the merge without a checkout, after the branch's own checks. The red step also skipped that run's main GameTests. The next merges had put the count right by 8b677ce33.
- `tools/land.sh` now builds the list again from the merged files (`python3 tools/known_issues.py --land TREE`) before it makes the merge commit, and merges nothing if the files can't be built (an issue in no area).
- Tests: `tools/test_land.sh`, two branches that each fix an issue on one main, and an issue in no area. Without the new lines in `land.sh` it fails with "the landed list counts 3 open now, not 2".
- A row on the Running page (decided alone, yours to undo): `n1221n-da-land-issue-list`.
- Known issues: none.
- Not seen in a client: a tool.
