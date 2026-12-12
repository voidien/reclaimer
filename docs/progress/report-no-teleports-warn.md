## Tool: the play-test report warns when a recording has no teleport lines (2026-12-11, report-no-teleports-warn)

- The record-teleports builder's idea: `tools/playtest_report.py` now says at the top "No teleport lines, but N pull back, respawn or dimension lines: if the server's build is from before record-teleports (2026-12-11), its /tp, respawns and other deliberate moves read as snaps and pull backs here." when a recording has any of those and no `teleport` line at all (a respawn always teleports, so a new build always writes one). At the weekend's play test a server on an older jar is then seen at once, rather than its `/tp`s read as lag. Listed in `docs/debug-commands.md`.
- Tests: `tools/test_playtest_report.py` `test_pull_backs_with_no_teleport_lines_warn_of_an_old_server_build` (the fixture's two pull backs warn; one teleport line takes the warning away). Seen to fail (`tools/fault.py`): 2 of 2 caught (the warning never given; given whenever anything moved).
- Not seen in a client: a tool's text.
- Ref: `report-no-teleports-warn`.
