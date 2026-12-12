## Tool: the report names a server's bundle "server" in Bundles too (2026-12-12, report-bundle-names)

- `tools/playtest_report.py`: a server's `system.txt` names no player, so "Bundles" headed its line with the whole file stem (`20261212-021246-server`), while "Problems" and the client headings already said `server`. One helper, `bundle_player`, now names a bundle by its file name (`<stamp>-<player>.zip`) in all three. Seen in the dedicated-server kick check (`~/Projects/reclaimer-audit/solo-1211b/kickbundle/out/report.md`).
- Test: `test_problems_give_each_bundle_s_crash_reports_and_the_log_lines_naming_the_mod` (the server's bundle now carries a `system.txt`). Seen to fail (`tools/fault.py`): 1 of 1 caught (the stem put back).
- Decisions pending (for the owner):
  - None (wording in a tool's report).
- Not seen in a client: no text a player reads changed.
- Ref: `report-bundle-names`.
