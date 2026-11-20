## Jump drive PR 2c: the places that make themselves known (2026-11-20)

Build order step 8, the jump drive (the Jump Drive page, rows `n1119l-jump-*`: "points made by themselves at stations, Backup Cores and Relays, each known once any body of yours, a shell included, has been there"). The plan's PR 2c, after the saved list and the marks (2b).

- `ship/jump/JumpVisits`: once a second, for each level, every station and Relay its lists hold becomes a known place of each online player with a body in that level within config `jump.knownReach` (64 blocks) of it: the player, or a shell of theirs. Each place a player knows takes its name and place from the level's list while the list has it, so a station aboard a moving vessel, or a Relay a ship carries, is where it was last seen; one the list has dropped keeps where it was. The kinds are `void_reclaimer:station` (the heart's id) and `void_reclaimer:relay` (the Relay's own id). The player's own Backup Cores are always known, from their own list, so they are not kept here; the list screen (PR 5) reads them.
- `JumpPlaces.seen(near, listed)`, pure.
- Counted: the player wherever they are (in whatever body they are linked into), and their parked shells. Not counted: a helper drone at work on its own; its rows are drones, not shells (`link/CLAUDE.md`), and the page did not say.
- Tests: `JumpPlacesTest.aLookRoundLearnsWhatIsNearAndMovesWhatIsKnownButLearnsNothingFar`, `JumpKnownGameTests.aRelayNearAnyBodyOfYoursBecomesKnownAndOneFarDoesNot`.
- Docs: `docs/design/ships-and-stations.md` (the plan: PR 2c built).

Seen to fail (`tools/fault.py`): with the reach check opened far past 64 blocks, with a known place not moved to where its list now has it, and with shells not counted, the tests fail all three times.
