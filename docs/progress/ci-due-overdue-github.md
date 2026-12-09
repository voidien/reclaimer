## Tooling: an overdue full CI says to record GitHub's run (2026-12-09, ci-due-overdue-github)

Since 2026-12-09 the full set runs on the GitHub mirror on every push to `main` (workflow rule 8), but `tools/ci_due.py`'s "overdue" line still told the shipping session to "stop shipping and run it on this machine now, unless the other machine has said it is running it". The stretch of 2026-12-09 saw it on every ship and had to ignore it.
- `tools/ci_due.py`: the overdue line now says to finish the ship in hand, then record the green GitHub run that holds the merges (`python3 tools/ci_gh.py --record`), with a red run on `main` getting its fix PR first. The module's and `decide`'s docstrings say the same. The "due now" line already said to record; the counts, the ceiling and the "due soon" line are unchanged.
- Tests: `tools/test_ci_due.py`'s overdue test now asserts the new words (43 tests pass). The reclaimer-guard mod's test feeds its own fixed line, so it is untouched.
- Not seen in a client: a tool's wording.
- Known issues: none.

## Decisions pending (for the owner)
- (n1209m-da-ci-due-overdue-words) The overdue line's new wording was decided alone (a tool's words): it names the GitHub record step rather than a local run, because no machine here runs the full set since 2026-12-09.
