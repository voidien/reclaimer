## Tools: `ci_due.py` sees a restart test in any class (2026-11-15)
- `tools/ci_due.py` knew a restart test only by its file, `gametest/Restart*.java`, but seven GameTest classes hold restart pairs, so helm-restart-hold (fda601a58), whose pair is in `AeronauticsGameTests`, landed with "Full CI: not due". The full CI was run on it by hand all the same (the owner's rule: straight after a restart-test change).
- Now a merge is also due at once when a GameTest file changes a line inside a `<name>BeforeRestart` or `<name>AfterRestart` method (from its signature to its closing brace, in the old file for a removed line and the new one for an added line) or a line naming one, or when `.github/workflows/build.yml` changes a restart matrix name or a `tools/restart-test.sh` line. A change beside a restart test in the same file, or a comment in the workflow, is still not due.
- Replayed over main's last 60 merges: the only new "due" is helm-restart-hold; the three restart merges before it were already due by `RestartGameTests.java`.
- Tests: `tools/test_ci_due.py`, four new cases (a pair in another class, a change inside a restart test's body, a change beside one, a workflow line); the three "due" cases fail on the old tool.
- Docs: `docs/debug-commands.md`, the `tools/ci_due.py` row.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
