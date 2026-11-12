## Ship docked and undocked events (CC track, item 1, the first half of PR 7)
- **Two new events in `api.event`,** for addons and for the Docking Clamp's CC events that come next:
  - `ShipDockedEvent`: a Docking Clamp has just docked a ship. Carries the clamp's block, the station's id, the id and name the ship had, and where its blocks are now in the station's plot. Posted last in `DockingClampBlockEntity.dock`, with the clamp already reading as docked.
  - `ShipUndockedEvent`: a clamp has just let its ship go. Carries where the clamp is or was, the station's id (null if no ship is there any more), the new ship's id and its name. Posted where the ship is made again, so a clamp that was broken or blown off tells it too, a tick later.
- Both are told only: nothing to change or cancel. A ship turned away, a clamp that already holds its ship, a clamp holding nothing and a ship with no block left fire nothing.
- Docs: two rows in `docs/design/extension-points.md`.
- Tests: GameTest `StationGameTests.aClampTellsOfAShipDockedAndLetGo` (aero suite) with the test listeners (`TestEventListeners.SHIP_DOCKINGS`, ships named `vr_test_...`): no ship at the face tells nothing; a docking is told once with the right clamp, station, ship and blocks; docking again tells nothing; letting go is told once with the new ship's id; letting go of nothing tells nothing; a second docking and a broken clamp are told too.
- **Fault checks (`tools/fault.py`), each caught by the test:** a docking not told; the station's id given as the ship's; the blocks' old places given, not the new; the letting go told for the block above the clamp; the letting go told with no name.
- `StationGameTests` passes whole (aero, 29 tests).
- **No reviewer agent** (rule 9): nothing saved changes, no networking; the extension point is two told-only events.

## Ideas for the owner
- **A docking an addon can refuse.** `ShipDockedEvent` comes after the ship is docked and cannot be cancelled. A second, cancellable event just before the blocks move would let an addon or a datapack script refuse a docking (a locked port, a toll). Not built: say if you want it.
