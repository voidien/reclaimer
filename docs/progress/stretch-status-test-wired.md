## Tests: every Python tool test runs in the full CI, and a unit test keeps it so (2026-11-30)
- **What changed:** the owner's answer to row n1201a-t-tool-gaps on the 11-30 audit page, "Run test_stretch_status.py in verify and the full CI". `tools/test_stretch_status.py` (added 11-29) ran nowhere. It passed as it was (8 tests, 13 s) and now runs:
  - in `tools/verify.sh`, when `tools/stretch-status.sh` or its test changes, and on `tools/verify.sh all`;
  - in the full CI, as a line of the "Tool tests" step of `.github/workflows/build.yml`, which `tools/ci-local.sh` reads.
- **The other gaps:** the same count found 14 more Python tool tests that `tools/verify.sh` runs but the full CI never did: `test_ci_due`, `test_ci_reset`, `test_config_stale_check`, `test_datagen_cache`, `test_fault`, `test_known_issues`, `test_mods_refusals`, `test_progression`, `test_pseudo_locale`, `test_quick_gui`, `test_reachability`, `test_run_log`, `test_verify_order` and `decision-page/test_build`. Each passed alone first, all of them offline, in about 13 s together, so they join the step too.
- **The check:** a new unit test, `ToolTestsListedTest`, reads the "Tool tests" step as `tools/ci-local.sh` does, from its name to the next step. It fails naming every `tools/test_*.py` and `tools/*/test_*.py` that the step does not run, so the next new tool test cannot be left out. It also checks its own reading of a sample step, and that its walk of `tools/` finds tests at both depths. It is in `fastTest`, and `build.gradle`'s comment on the tests that read `build.yml` names it.
- **Tests:** `fastTest` passes. The "Tool tests" step, run as `tools/ci-local.sh` runs it (`bash -euc` on its lines), passes in 29 s, and `tools/test_verify_order.py` passes with the new `verify.sh` line. Faults caught (`tools/fault.py`, unit), each read:
  - the `test_stretch_status.py` line removed from `build.yml`: `everyToolTestRunsInTheFullCi` fails with "[tools/test_stretch_status.py] not in the "Tool tests" step of .github/workflows/build.yml".
  - the step read past its end (`continue` for `break`): `theStepIsReadOnlyToItsEnd` fails, the sample's `tools/test_after.py` read as listed.
  - the walk of `tools/` one level deep: `theWalkFindsBothKinds` fails with "the walk found no tools/*/test_*.py".
- **Left:** the 10 shell tool tests (`tools/test_*.sh`) are not in the full CI, and the check does not look at them. Four Python tests (`test_bench_report`, `test_fresh_world`, `test_quick_idle`, `test_ideas_built`) run in the full CI but never in `tools/verify.sh`. Both are in the ideas below.

## Ideas for the owner
- (n1130x-shell-tool-tests) **The shell tool tests in the full CI too.** The 10 `tools/test_*.sh` (`test_land`, `test_ship`, `test_heavy` and others) run only when `tools/verify.sh` picks them; the full CI never does. They would need a look first: some may take the heavy lock or a real worktree. Then `ToolTestsListedTest` could cover `.sh` too.
- (n1130x-verify-touches-check) **A check that every tool test has a touches line in `tools/verify.sh`.** Four Python tests run in the full CI but never on a branch that changes their tool. The same unit test could read `verify.sh` for each test's name.

## Decisions pending (for the owner)
- None.
