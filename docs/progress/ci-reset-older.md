## Tools: ci_reset.py refuses a run older than the last green one (2026-11-30)
- **What changed:** `tools/ci_reset.py` refuses a hash older than the run `HANDOFF.md` already names as the last green (an ancestor of it): recording it would move the start of the game-code merge count back before a newer green run, so the count would read high and a run would be asked for that is not owed (the owner's idea n1128o-ci-reset-older, kept for later on 2026-11-28 and built now on the briefing's "the Later debug tools we would use"). A named hash it cannot find is not judged. `docs/debug-commands.md` says so.
- Closes: n1128o-ci-reset-older
- **Tests:** `tools/test_ci_reset.py` `test_it_refuses_a_run_older_than_the_last_green_one` (a newer run recorded, the older one then refused and nothing written).
- **Fault checks (`tools/fault.py`):** the older run never looked for: caught, that test failed.

## Decisions pending (for the owner)
- None.
