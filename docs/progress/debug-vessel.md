## Debug: `debug vessel` says which step of the recorder's vessel lookup found the ship (2026-12-12, debug-vessel)

- Under the owner's standing yes to read-only debug commands and play-test data tools, for the weekend's multiplayer play test: `/void_reclaimer debug vessel [<player>]` (`debug/VesselReadout`) prints each step of `PlaytestRecorder.vessel` for the caller or the player named, in the recorder's order: 1 held (`Holds.vesselOf`), 2 seat (the Helm seat's ship, "not seated" or "seated, ship gone"), 3 tracked (Sable's tracking or vehicle ship), 4 deck (the probe under the feet: the ship, the block's id and its position in the ship's own coordinates, or "nothing within 1.25 blocks"), then `Recorder writes:` the answer and the step that gave it. Works from the server console with a player named (`/execute in void_reclaimer:deep_space run void_reclaimer debug vessel Tester2`).
- The recorder's deck probe now returns what it hit (`PlaytestRecorder.deckProbe`, a `DeckHit` of ship, position and block state), shared by the recorder and the command; `deckUnder`, and so the recorder's `vessel` column, are unchanged.
- Tests: `PlaytestVesselGameTests.debugVesselNamesTheStepThatFoundEachShip` (aero): a seated pilot (step 2, seat), a player standing on the deck (step 4, deck, with the block) and a player four blocks over it (none); `aPilotAndAPlayerOnTheDeckRecordTheirShip` still holds the recorder's answers.
- Seen to fail (`tools/fault.py`): 3 of 3 caught (the seat step skipped, the steps read from the last, the deck step dropped from the answer).
- Decisions pending (for the owner):
  - (n1211w-da-debug-vessel-label) a ship reads `Vessel <name> (<first 8 of id>)`, or the short id alone when unnamed: both name and id, as the task asked, where `ShipSpeed.vessel` gives only one (wording; decided alone).
  - (n1211w-da-debug-vessel-answer) the answer line prints what `PlaytestRecorder.vessel` itself returns, and names the first step that found a ship; if that step's ship is not the answer it says so, rather than repeating the lookup's logic (tool; decided alone).
- Not seen in a client: a command's text in chat (a console reply).
- Ref: `debug-vessel`.
