## Tool: the play-test report opens with a table of every player (2026-12-12, report-at-a-glance)

- With 4 to 8 testers over hours, the report's "Players" section is a long block a player; comparing who was pulled back, snapped, kicked or lagged meant reading each one. Now an "At a glance" table under the heading gives a row a player: minutes online, pull backs, snaps (less those a teleport explains), carried moves, kicks and errors, deaths and ping p95, worked out by the same functions as the player's own section so the two cannot disagree. Rehearsal 3's zips: Dev 0/0/50 carried, Tester2 3 snaps, 15 carried, 1 kick, as in their sections. Under the owner's yes to play-test data tools.
- Test: `tools/test_playtest_report.py` `test_at_a_glance_gives_each_player_s_numbers_of_their_section`. Seen to fail (`tools/fault.py`): 6 of 6 caught (snaps a teleport explains counted, every leave counted as a kick, deaths dropped, the pull back column fed the snaps, the table left out, ping p5 for p95).
- Decisions pending (for the owner):
  - (n1211w-da-report-at-a-glance) the table's columns and its place under the heading, before "Bundles" and "Problems" (tool; decided alone).
- Not seen in a client: a tool's text.
- Ref: `report-at-a-glance`.
