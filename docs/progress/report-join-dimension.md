## Tool: the report's old-build hint leaves out the join's own move to deep space (2026-12-12, report-join-dimension)

- `tools/playtest_report.py`, `report`: "No teleport lines, but N pull back, respawn or dimension lines" (a hint that the server's build predates `record-teleports`) counted the `dimension` line every join writes, in the join's own tick, as the spawn sends the player from the Overworld to deep space. So every session where no one used `/tp` showed the hint on a current build. Seen in a kick check on a dedicated server (`~/Projects/reclaimer-audit/solo-1211b/kickbundle/`, which also showed `bundle-on-leave`'s kick path: `Kicked Dev`, then `bundle on leaving the world: 28 files`, and the report read the kick and Dev's client). A player's dimension line within 1 s of their join no longer counts; a later one does.
- Test: `test_the_join_s_own_move_to_deep_space_is_no_hint_of_an_old_build`. Seen to fail (`tools/fault.py`): 2 of 2 caught (the join's line counted again; any later dimension line taken as the join's).
- Decisions pending (for the owner):
  - None (a bug in a tool's report).
- Not seen in a client: no text a player reads changed.
- Ref: `report-join-dimension`.
