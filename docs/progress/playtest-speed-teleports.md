## Multiplayer: the play-test report leaves a teleport's second out of a player's speed (2026-12-12, playtest-speed-teleports)
Found in a dry run of `tools/playtest_report.py` on the 12-12c pull-back loop's recordings, ahead of the weekend's play test: a player's line read "speed: top 31342.2 b/s, average 501.4 b/s" for a Drone on a 60 b/s deck, the sample after a `/tp` or a scene's move reading the jump as speed. A triage reading that line would look for a speed bug that is not there.

- `moved_speeds`: a sample whose second holds a deliberate teleport (any cause but a correction, the same rule the snaps and pull backs use, `NOT_EXCUSED`) sets neither the top nor the average, and the line says how many were left out ("; 1 sample across a teleport left out"); a mark's "speed A to B" reads the same way. A correction's second still counts: that move is the server's answer to the body's own.
- On the loop's first run: Dev top 57.1, average 4.0 b/s (1 sample left out); Tester2 top 58.9, average 32.2 (4 left out); the marks' highs 18 to 59 b/s where they read 31,342.
- Tests: `tools/test_playtest_report.py`, `test_a_sample_across_a_deliberate_teleport_sets_no_speed_but_one_across_a_correction_does` (new: the /tp's 200 b/s left out, the correction's 25 kept, a mark across the /tp reads 0 to 6); 35 pass. Fault by hand: the filter off, the new test failed (top 200.0, average 21.0).
- Not seen in a client: a tool's text.

Known issues: none.

## Decisions pending (for the owner)
- (n1212c-da-playtest-speed-teleports) The play-test report leaves a sample whose second holds a deliberate teleport out of a player's top and average speed, and says how many; a correction's still counts. Decided alone (a tool).
