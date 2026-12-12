## Debug: the recorders write when Sable tracks a player on a ship (2026-12-12, `record-sable-track`)

Solo 12-12a, for the let-go pull back (`docs/known-issues/mp-held-release-late-packet.md`): the ship-leave grace (`ship-leave-grace`, parked) rests on Sable tracking a released player on the ship, and the 12-11 rehearsal found the server's tracking null after a let-go. These lines show it in any recording.
- `PlaytestFormat.trackChanged(before, now)`: a line is due when the tracked ship's id changes (empty for none; before the first tick only a ship is worth one).
- The server recorder (`debug record`) writes `sable_track` {`ship`, `pos`} each tick that Sable's tracking of a player starts, ends or changes ship; the client recorder (`/vrclient record`) writes the same by its own copy (held flag, place, velocity and `ship`), reset with the held state at each start.
- `tools/playtest_report.py`: a "Sable tracking" line in a player's section (server) and a client's, with starts, ends and how many releases found the player tracked at the release or within 3000 ms after.
- `docs/debug-commands.md`: the two record rows and the report paragraph.

Tests: `PlaytestTrackTest` (unit, `trackChanged`), `tools/fault.py` on it: 2 of 2 caught (a first sight with no ship, a change of ship); two report tests (`test_sable_s_tracking_is_counted_and_each_release_is_checked_for_it`, `test_a_client_s_sable_tracking_is_set_beside_the_server_s_releases`), seen to fail with the 3000 ms window widened tenfold.
Not seen in a client: no player text; the lines were not seen in a real recording yet (heavy jobs paused this stretch): the next `mp.sh check-held` shows them.

## Decisions pending (for the owner)
- (n1212a-da-record-sable-track) Decided alone, a debug aid under the standing yes to play-test data tools: both recorders write a `sable_track` line at each start, end or change of Sable's tracking of a player, and the report counts them beside the releases. Keep or Undo it.
