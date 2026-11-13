
## CC: a docked vessel's own computer hears `vr_autopilot_done ... docked` (2026-11-12)

A clamp that takes a vessel moves its blocks into the station. CC: Tweaked closes a computer whose block is removed and keeps no instance (`AbstractComputerBlockEntity.setRemoved` to `unload` to `ServerComputer.close`; the instance id is not saved), so the vessel's computer starts again in the station with its `listen()` gone, and the `docked` end of its command reached nobody. Now the end waits for it.

- **`ShipDockedEvent.getLanding(BlockPos inVessel)`** (`api.event`): where a block of the ship, by its old place in the ship's plot, is now in the station's. Null for a place that held no block of the ship. A new constructor takes the old places in the order of the blocks; the old constructor stands, and an event made with it answers null for every place. `station/DockingClampBlockEntity.dock()` posts with the new one (the one line changed in `station/`, agreed with reclaimer).
- **`HelmAutopilotEndedEvent.getMovedTo()`** (`api.event`): after `docked`, the Helm's block now, in the station's plot; null for every other end. A new constructor takes it; the old one stands. `ship/DockingAutopilots` fills it from `getLanding`.
- **`ListeningComputers.hold(level, pos, ticks, event, values...)`** (`compat/cc`): queues to the computers listening at the place, and with none there keeps the event for that many ticks; the first `listen()` for the place in time is handed it, once. Never saved; emptied when the server stops; entries past their time go at the next `hold`.
- **`CCEventBridge`** holds a `docked` end at `getMovedTo()` for `DOCKED_END_HELD_TICKS` (200 ticks, a constant). The old place is still queued to as before.
- Docs: `docs/CC_PERIPHERALS.md` (`approachDock()`, `vr_autopilot_done`), `docs/design/extension-points.md` (both events' rows), `docs/design/ships-and-stations.md` ("The autopilot", the owed game checks), `HelmPeripheral.approachDock`'s javadoc.

**Tests** (aero suite):
- `AeronauticsGameTests.aDockedVesselsComputerHearsOfTheDockWhenItListensAgain` (X 370_000): a script's `approachDock` docks; the end says where the Helm went, a Helm the clamp holds stands there, a computer that calls `listen()` on it 5 ticks later hears `vr_autopilot_done approachDock docked` once, and a second one a tick later hears nothing.
- `AeronauticsGameTests.aDockedEndIsNotKeptPastItsTime` (X 371_000): the same 202 ticks after the dock; it hears nothing.
- `StationGameTests.aClampTellsOfAShipDockedAndLetGo` (the event's extension test) now reads `getLanding` for each of the ship's three blocks and for a place that was none of them.

**Seen to fail** (`tools/fault.py`, cold): five faults, five caught: the clamp posting with the old constructor (the station test); `DockingAutopilots` passing no landing; `listen()` not taking the kept event off; an event past its time still handed over (the late test); the bridge never holding.

**In-game check still owed (client):** a real computer aboard a ship, its startup program calling `listen()` then `os.pullEvent("vr_autopilot_done")`, docked by `approachDock()`: it restarts in the station and prints `approachDock docked`.

## Known issues
- The test computers are stand-ins: no test restarts a real CC computer, so "a real startup finishes within 200 ticks" is the in-game check above, not a test.
- The kept end goes to the first computer that listens at the Helm's new place, whichever it is: one on a wired modem that reaches the docked Helm could take it before the vessel's own.
- A vessel let go again within the 10 seconds leaves the kept end at the place in the station's plot, where it lapses unheard.

## Decisions pending (for the owner)
- **The `docked` end is kept 10 seconds for the restarted computer.** Built: 200 ticks, a constant (`CCEventBridge.DOCKED_END_HELD_TICKS`), handed to the first `listen()` on the docked Helm. Other choices: not at all, scripts read `isDocked()` (as before); a config value; or keeping the computer's listener across the move, which CC does not allow since it makes a new computer instance.
- **`getMovedTo()` on `HelmAutopilotEndedEvent`** is new public API beyond the one `ShipDockedEvent` getter that was agreed. It is how the CC side learns the new place without knowing of clamps. The other choice: the bridge works it out itself from `ShipDockedEvent`, with the two events' order to get right.

## Ideas for the owner
- **`vr_docked_here` for a docked Helm**, an event of its own with the station's name and the clamp's place, kept the same way: a restarted script would know where it is without asking `isDocked()` and then looking for the clamp.
- **A general "the block moved" hand-over in `ListeningComputers`**: an undock moves the Helm and restarts its computer too, so a script flying out hears nothing of `vr_undocked` either. `hold` now makes that a few lines for `ShipUndockedEvent`.
