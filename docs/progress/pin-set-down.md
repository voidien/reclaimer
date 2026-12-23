## 2026-12-23: Fix: a pin finds its block after its ship was set down far off (`pin-set-down`)
- The known issue `block-identity-3`: a block pinned (or a machine on the far list) aboard a station was lost when the station flew out of the 16-block search reach and was set down with the pin not read meanwhile. Since pins and rows are read once a second, that is a player off the server (a multiplayer guest).
- As Simulated lays a ship's blocks down (`mixin/ShipSetDownMixin`: a station, a dock, a Physics Assembler), `control/SetDowns` notes where each block with an id goes, by its id and its old plot place. `HudPins` and `FarScreenPlaces` put a pin or a row there first, so it is the exact place and no copy by the old spot is taken.
- A landing not loaded now is kept as the pin's place; nothing is loaded. A ship that unloads or is removed notes nothing, and a pin aboard an unloaded ship stays as it is.
- `debug pins` says when a pin's ship was set down in a chunk not loaded now.
- No save format change: the moves are kept for the session (the newest 4096).
- Tests: `SetDownsTest` (unit); `PinSetDownGameTests.aPinNotReadWhileItsStationFlewOffAndWasSetDownFindsItsChest` (the reported case, 200 blocks, with a copy by the old spot, and a far-list row) and `aPinGoesToAnUnloadedLandingOnlyOnceItsShipIsGone`.
- Seen to fail: 10 of 10 faults (6 GameTest, 4 unit).
- Not seen in a client: server side only, the pin's mark is drawn as before.
- Left: the server stopping before the player is back forgets the moves (`docs/known-issues/block-identity-3.md`, narrowed).

## Decisions pending (for the owner)
- (n1223d-q-pin-set-down-save) Taken: the moves are kept only while the server runs. Saving them with the level would need a new saved field.

## Ideas for the owner
- (n1223d-idea-fault-group) **`tools/fault.py --group` keeps two faults of one source file out of the same run.** In `pin-set-down` one fault broke the test of another, which then counted as caught for the wrong reason, and running it again alone cost about 10 minutes. (section: tooling)
