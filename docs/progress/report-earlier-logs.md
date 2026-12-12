## Tool: the report's Problems read the earlier games' logs too (2026-12-12, report-earlier-logs)

- With `bundle-earlier-logs` a bundle carries the newest 2 earlier logs (`logs/*.log.gz`), the crashed game's among them when a tester bundles from the next game; `tools/playtest_report.py`'s "Problems" read only `logs/latest.log`, so the errors of the game that crashed stayed out. Now it reads `latest.log` and every `logs/*.log.gz` in a bundle, counted together; a `.gz` that is not gzip is skipped. Under the owner's yes to play-test data tools.
- Test: `tools/test_playtest_report.py` `test_problems_read_the_earlier_games_logs_a_bundle_carries`. Seen to fail (`tools/fault.py`): 3 of 3 caught (no earlier logs read, read without unzipping, a broken one stopping the report).
- Decisions pending (for the owner):
  - None (the counting is `report-problems`' row; reading the earlier logs follows from `bundle-earlier-logs`' row).
- Not seen in a client: a tool's text.
- Ref: `report-earlier-logs`.
