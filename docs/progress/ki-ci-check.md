## Tools: the full CI checks the known-issues list too (2026-11-30)
- **What changed:** the workflow's "Tool tests" step, which `tools/ci-local.sh` reads as its own tool step, now runs `python3 tools/known_issues.py --check`, so a `docs/known-issues.md` that no longer matches its files (a hand edit, or a merge that took one side's list) turns the full CI red on `main`, as `tools/verify.sh` already refuses it on a branch (the owner's idea n1128f-ki-ci-check, kept for later on 2026-11-28 and built now on the briefing's "the Later debug tools we would actually use").
- Closes: n1128f-ki-ci-check
- **Tests:** `tools/test_known_issues.py` `FullCiChecksTheListTest`: the tool step, read out of `.github/workflows/build.yml` by the awk `tools/ci-local.sh` itself holds, runs the check.
- **Fault checks (`tools/fault.py`):** the step's `--check` dropped: caught, the test failed.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- None.
