## CC events, PR 7: the Docking Clamp (CC track, item 1)
- `vr_docked` and `vr_undocked` go to the computers listening to a Docking Clamp, each with the ship's name (an empty string for a ship never named), from `ShipDockedEvent` and `ShipUndockedEvent`.
- `listen()` and `stopListening()` on `DockingClampPeripheral`.
- A clamp that is broken lets its ship go a tick later; by then it is no peripheral, so no computer is told (the game-bus event still fires).
- Docs: `docs/CC_PERIPHERALS.md` (the clamp's functions, events and a greeting script), `docs/design/ships-and-stations.md` (the "Done, PR 7" line).
- Tests: GameTest `StationGameTests.aListeningComputerHearsItsClamp` (aero suite): a real station, clamp and visiting ship; `listen()` and `stopListening()` called through CC's own peripheral object; docking and letting go asked of the clamp itself, because `dock()` and `release()` need the main thread and the test has no Lua machine to wait on one. The listening computer hears one `vr_docked` and one `vr_undocked` with the ship's name; letting go of nothing tells nothing; a computer that never asked hears nothing; `stopListening()` empties the list. `CCPeripheralGameTests.theDockingClampIsAPeripheral` now asks for `listen` and `stopListening` too.
- **Fault checks (`tools/fault.py`), each caught by the test:** `vr_docked` queued for the block above the clamp; `vr_undocked` with no name; `listen` answering `false`; `stopListening` answering `true` and ending nothing.
- `StationGameTests` (aero, 30 tests) and `CCPeripheralGameTests` (main, 32 tests) pass whole.
- **In-game check still to do** (needs the client): the greeting script on a station with a monitor.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point in this half.

## Ideas for the owner
- **Tell the docked ship too.** `vr_docked` goes only to the clamp's computers. The visiting ship's Helm already answers `isDocked()` and `getDockedTo()`; it could also hear `vr_docked` (the station's name) and `vr_undocked`, so a ship's own computer can shut its engines down on arrival. Not built: say if you want it.
