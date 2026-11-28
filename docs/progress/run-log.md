## run-log: every check of a verify and a full CI leaves a line in a shared run log (2026-11-27)

The owner's go of 2026-11-27 on the audit's proposed patch: the audit had to dig run times, failing tests and flaky suites out of session logs, and the next one should not.

- `tools/run_log.py`: `append` writes one JSON line (time, commit, branch, machine, tool, suite, seed, seconds, result, the tests that failed, read from the check's log) to `void-reclaimer-runs.jsonl` in the common git directory, shared by every worktree and tracked by none; `read` prints runs and failures by suite with median and 90th-percentile seconds, the tests that failed most, and the flaky suites (failed and passed on one commit). Appending never fails a run.
- `tools/verify.sh` and `tools/ci-local.sh` write a line for each check and one for the whole run.
- **The seed (the owner's ask):** a full CI's main-suite lines (`gametests`, or each lane's) and its `all` line carry the batch-order seed that `ci-local.sh` picked and saved (`ci-shuffled-order`); its other steps, which are not shuffled, carry none.
- Tests: `tools/test_run_log.py` (three; `verify.sh` runs it when the tool changes). Docs: `docs/debug-commands.md` (a row), `docs/testing.md` ("The run log").
- The file starts empty: the full CI of 8b041b77f ran before this and is not in it. Each machine keeps its own file; the T14's lines are not seen here.

Faults caught: 1 of 1 (the seed left out of the line: "AssertionError: Lists differ: ['574626712', None] != [None, None]").

Not seen in a whole full CI: `ci-local.sh`'s own `step` and `run_log` were run against a scratch log (the seed on `gametests` and `gametests-lane1`, none on `aeronautics`, a failed step written as fail); the next full CI is the first whole run, and its lines should be read then (`python3 tools/run_log.py read --tool ci`).

Known issues: none.
