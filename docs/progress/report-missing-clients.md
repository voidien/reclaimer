## Tool: the report names the players whose client recording no bundle holds (2026-12-12, report-missing-clients)

- `tools/playtest_report.py`, `glance_section`: under the "At a glance" table, "No client recording from: A, B (...)" names each player on the server's recording whom no client file or bundle given names, by its rows' `player` or, for a file with samples, the bundle's name. An empty client file (0 s sampled) names no one: it lists under every session of a weekend. Whoever collects the zips knows whose `/vrclient record bundle` to ask for while the testers are still around; without it a player's frame rate and marks are missing. Tried on rehearsal 3's zips: its first session had neither client's recording (both started later), the second had both. Listed in `docs/debug-commands.md` (the report's paragraph).
- Test: `test_at_a_glance_gives_each_player_s_numbers_of_their_section` (no clients: all three named; a loose client file of Kim: Alex and Sam; an empty client in Sam's bundle: all three) and `test_bundles_give_the_newest_server_recording_and_each_player_s_client` (Alex's and Kim's bundles: Sam). Seen to fail (`tools/fault.py`): 3 of 3 caught (the line never shown, the rows' names dropped, an empty client counted).
- Decisions pending (for the owner):
  - Built under the standing yes for play-test data tools; row `n1211w-da-report-missing-clients` (Keep / Undo it).
- Not seen in a client: no text a player reads changed.
- Ref: `report-missing-clients`.
