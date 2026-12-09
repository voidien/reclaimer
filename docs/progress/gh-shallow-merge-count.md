## Tooling: the sections test expects the merges git has, so the GitHub mirror's tool tests run again (2026-12-09, gh-shallow-merge-count)
- Red on the GitHub mirror: every Actions run on `main` since 511f11961 (2026-12-09) failed its "Tool tests" step. Since about 11:30 the step failed on `test_mission_sections.py`'s `test_moves_from_prints_what_another_map_places_elsewhere`: "Regex didn't match: '^0 of (50|0) merges move$' not found in '0 of 1 merges move'". The step stops at its first failure, so the 23 tool tests after it had not run there since. The build, the GameTests' jobs and all restart jobs passed (69 of 70 jobs in run 48325025532).
- Root cause: `actions/checkout` fetches `main` at depth 1 and names it `origin/main`, so `sections.git_merges(50)` finds one commit. The test allowed 50 (a full clone) or 0 (no `origin/main`), never the depth-1 case.
- A second test was waiting behind it: run in a depth-1 clone, `test_stretch_status.py`'s `test_it_names_main_the_count_and_this_worktree` fails too, because the commit HANDOFF.md names as the last full CI is not in the clone, so `tools/ci_due.py --status` counts nothing (its message then says HANDOFF.md "names no last run", which is not quite true: the run is named, but its commit is missing). Every other tool test the workflow runs passed in the depth-1 clone.
- Fix: the build job's `actions/checkout` takes the whole history (`fetch-depth: 0`), so the tool tests read git as a full clone has it; the restart and Aeronautics jobs keep depth 1 (they read no history). The sections test also reads the count from git (`main_history`: `rev-list --count --first-parent -n 50 origin/main`, 0 when there is none) and expects exactly that line, so it holds in any clone. No tool changes.
- Checked: in a depth-1 clone (`origin/main` set to its one commit, as the mirror's checkout has it) the sections test passes; in a full clone both it and the stretch-status test pass.
- Fault (the count forced to 50, in the depth-1 clone) caught: "'0 of 1 merges move' != '0 of 50 merges move'".
- Idea (one line): `ci_due.py --status` could say "the last run's commit is not in this clone" when HANDOFF.md names a commit git does not have, rather than "names no last run".
- Not seen in a client: a test and CI change.

## Decisions pending (for the owner)
- None.
