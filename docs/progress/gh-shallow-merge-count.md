## Tooling: the sections test expects the merges git has, so the GitHub mirror's tool tests run again (2026-12-09, gh-shallow-merge-count)
- Red on the GitHub mirror: every Actions run on `main` since 511f11961 (2026-12-09) failed its "Tool tests" step. Since about 11:30 the step failed on `test_mission_sections.py`'s `test_moves_from_prints_what_another_map_places_elsewhere`: "Regex didn't match: '^0 of (50|0) merges move$' not found in '0 of 1 merges move'". The step stops at its first failure, so the 23 tool tests after it had not run there since. The build, the GameTests' jobs and all restart jobs passed (69 of 70 jobs in run 48325025532).
- Root cause: `actions/checkout` fetches `main` at depth 1 and names it `origin/main`, so `sections.git_merges(50)` finds one commit. The test allowed 50 (a full clone) or 0 (no `origin/main`), never the depth-1 case.
- Fix: the test reads the count from git (`main_history`: `rev-list --count --first-parent -n 50 origin/main`, 0 when there is none) and expects exactly that line. The tool is unchanged.
- Checked in a depth-1 clone with `origin/main` set to its one commit, as the mirror's checkout has it: the sections test passes (58, 4 skipped), and so does every tool test the workflow runs (listed in the PR body).
- Fault (the count forced to 50, in the depth-1 clone) caught: "'0 of 1 merges move' != '0 of 50 merges move'".
- Not seen in a client: a test change.

## Decisions pending (for the owner)
- None.
