## 2026-12-23: the status tool's test no longer counts every merge 19 times (`status-test-quick`)
- The full CI on `main` was stopped at its 40-minute limit in "Tool tests": `tools/test_stretch_status.py` runs the status tool 19 times, and each run counted all merges since the last full CI. After 43 merges in one landing that was over a minute each time.
- `ci-due-one-read` made one count take about 5 seconds. Here only the test of the count's own line asks for it (`VR_CI_DUE_TOOL` names another program for the rest), so the test's length no longer grows with each merge.
- Measured with both changes on a busy machine (load 20 to 38): 19 tests in 103 s.
- Tests: `test_stretch_status.py` also asks that the line says "not counted" when the count can't run.
- Seen to fail: `tools/fault.py`, 1 of 1 caught (the line says "counted" when the count never ran).
- Not seen in a client: a tool's test.
- Known issues: none.

Decisions pending (for the owner):
- n1222k-da-status-test: the test asks for the real count once and not 19 times. Decided alone (a test).
