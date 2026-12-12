## Debug: the bundle's earlier logs leave out the rotated debug logs (2026-12-12, bundle-no-debug-logs)

- `bundle-earlier-logs` took the newest 2 `logs/*.log.gz`, but the game also rotates `debug.log` to `logs/debug-N.log.gz` at the same moment (seen in a test client's `run/logs/`: `debug-1.log.gz` beside `2026-12-12-1.log.gz`, same time); a real client's debug log is far bigger, and the pair could push the game before out. Names starting with `debug` are now left out, as `debug.log` already was. Found checking a real `logs/` folder after the merge.
- Test: `PlaytestBundleTest.theNewestTwoEarlierLogsOfTheLastThreeDaysGoInBesideTheLatest` now has the newest `debug-3.log.gz`. Seen to fail (`tools/fault.py`): 1 of 1 caught (the filter removed).
- Decisions pending (for the owner):
  - None (follows `n1211w-da-bundle-earlier-logs`).
- Not seen in a client: no text a player reads changed.
- Ref: `bundle-no-debug-logs`.
