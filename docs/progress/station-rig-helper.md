## Tests: a small station for a GameTest in one call (2026-12-06, station-rig-helper)
- The owner's Build it on row n1205d-idea-station-rig-helper (answered 2026-12-06).
- Closes: n1205d-idea-station-rig-helper
- **What changed:** `gametest/ships/StationRigs`: `anchorStation(server, space, pos, name[, deck, onDeck])` clears the cube round `pos` as `clearArea` does, sets a Station Anchor facing north with a stone deck south of it, lets `onDeck` set blocks on the deck, names it and assembles it, returning what assembly said; it refuses a name a live ship already has. `anchorOf` finds the Anchor aboard, `remove` removes the station. `GameTestSpotsTest` reads an `anchorStation` call as a `clearArea` at its `pos`, so the net still sees these tests' spots. The `gametest` skill names the helper.
- **Tests:** `StationRigGameTests.anAnchorStationRiggedInOneCallTakesWhatItsDeckHolds` (aero; X 790_000): a three-block deck with a Gravity Generator set on it assembles, leaves the world empty, and the Anchor aboard reads "Assembled: 5 of N blocks"; a second station of the same name is refused. `GameTestSpotsTest`'s clearArea case gained an `anchorStation` call.
- **Seen to fail:** `tools/fault.py`, 4 of 4 caught: `onDeck` not run ("Assembled: 4"), the name not set ("no Anchor aboard a station named Rig 790"), the name check gone ("a second station of the same name was built"), and the spots scan not reading `anchorStation`.
- Check: none (under 100 lines of logic).
- Not seen in a client: test code only.

## Decisions pending (for the owner)
- n1206b-da-station-rig-spots: decided alone, yours to undo: `GameTestSpotsTest` reads `StationRigs.anchorStation` as a `clearArea` by its name. Why: the scan leaves out a helper only another class calls, so without it every rigged station's cleared cube would fall out of the clash net.
- n1206b-da-station-rig-name-check: decided alone, yours to undo: the rig refuses a name a live ship already has. Why: tests remove a station by name, and two of one name would let one test remove the other's (the reason `nameShip` refuses too).
