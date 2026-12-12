## Tool: the report reads the marks players make on their own client (2026-12-12, report-client-marks)

- `tools/playtest_report.py`, `report`: a mark made with the Backslash key ("Mark This Moment") or `/vrclient mark` is written only to that player's client events (`<stamp>-client-events.jsonl`; no packet), but "Marks" and the "At a glance" table read only the server's `debug record mark` lines. So every tester's own mark, the way PLAYTEST §9d asks them to flag a moment, was in the zips and missing from the report. Now both count, in time order, each with what every player was doing 5 s either side. Found in rehearsal 5 (`~/Projects/reclaimer-audit/solo-1211b/rehearsal5/`: a dedicated server, Dev and Tester2 recording, each marking once; the report said "Marks: none"). `docs/debug-commands.md` (the report's paragraph) says so.
- Rehearsal 5 also showed: Tester2, kicked, wrote its bundle on leaving (`bundle-on-leave`); Dev's game, ended by SIGTERM (`quick.sh stop`), wrote no stop line and no bundle, as the leave event never fires when the process is ended that way (a tester leaves by the menu or is kicked; a closed window was not tried). The report named Dev under "No client recording from".
- Test: `test_a_player_s_own_marks_from_their_client_count_beside_the_server_s`. Seen to fail (`tools/fault.py`): 3 of 3 caught (the table without client marks, the section without them, out of time order).
- Decisions pending (for the owner):
  - None (a bug in a tool's report).
- Not seen in a client: no text a player reads changed.
- Ref: `report-client-marks`.
