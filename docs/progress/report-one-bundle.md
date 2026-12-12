## Tool: the report's Problems line reads "1 bundle" for one bundle (2026-12-12, report-one-bundle)

- `tools/playtest_report.py`, `problem_section`: the clean line said "none in 1 bundles" on a single zip (seen on the real-client bundle check of bundle-no-debug-logs, `~/Projects/reclaimer-audit/solo-1211b/bundlelogs/out/report.md`). Now "1 bundle", "N bundles" otherwise. Found with the real-client check, which also showed the bundle right: `logs/latest.log` and the newest two `logs/2026-12-12-N.log.gz`, no `debug-N.log.gz`.
- Test: `test_problems_give_each_bundle_s_crash_reports_and_the_log_lines_naming_the_mod` also runs one clean bundle. Seen to fail (`tools/fault.py`): 1 of 1 caught (the plural put back).
- Decisions pending (for the owner):
  - None (wording in a tool's report).
- Not seen in a client: no text a player reads changed.
- Ref: `report-one-bundle`.
