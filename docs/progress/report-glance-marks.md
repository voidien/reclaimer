## Tool: the report's "At a glance" table counts each player's marks (2026-12-12, report-glance-marks)

- `tools/playtest_report.py`, `glance_section`: a "Marks" column, before "Ping p95": the marks each player made (the mark's `by`, else its player), so who flagged moments shows before reading the "Marks" section; a mark from the console is no player's. `docs/debug-commands.md` (the report's paragraph) lists it.
- Test: `test_at_a_glance_gives_each_player_s_numbers_of_their_section` (Kim's mark with no `by`, Sam's with one, the console's). Seen to fail (`tools/fault.py`): 2 of 2 caught (the `by` fallback dropped, the count left at 0).
- Decisions pending (for the owner):
  - None (a column in a tool's report; under the standing yes for play-test data tools, with `n1211w-da-report-at-a-glance`).
- Not seen in a client: no text a player reads changed.
- Ref: `report-glance-marks`.
