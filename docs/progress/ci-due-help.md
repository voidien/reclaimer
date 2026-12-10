## Tooling: ci_due.py -h prints its usage (2026-12-09, `ci-due-help`)
- `python3 tools/ci_due.py -h` (or `--help`) printed a Python traceback: the `-h` went to `git rev-list` as a commit. It now prints the three usage lines of the docstring, and any other unknown flag is refused with a one-line usage and exit 2.
- Tests: `test_help_prints_the_usage_and_an_unknown_flag_is_refused` in `tools/test_ci_due.py`.
- Not seen in a client: tool only.
