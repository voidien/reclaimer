## 2026-11-17: the docked ship's own computer hears `vr_docked` and `vr_undocked` (`ap-docked-ship-events`)
The owner's approved item of the Helm's autopilot follow-ups (`n1116z-ap-docked-ship-events`, "Build it"). Until now only a computer listening to the Docking Clamp heard a docking, so a ship's own computer could read `isDocked()` but never be told, and could not shut its engines down on arrival.

- **What it does.** A computer listening to a Helm (`listen()`) of a ship that docks hears `vr_docked` with the name of the station that holds it (what `getDockedTo()` then reads, `""` for a station with none). When the clamp lets the ship go, a computer listening to a Helm of the new ship hears `vr_undocked` with the name of the station it left. The clamp's own computers hear both as before, with the ship's name.
- **How.** Docking and letting go move the vessel's blocks, and its computers with them, and CC starts a moved computer again with nothing listening. So `CCEventBridge.holdAtHelms` keeps the event at each Helm's new place for `DOCKED_END_HELD_TICKS` (ten seconds, the time a docked autopilot end already waits) and gives it to the first computer that calls `listen()` there, once (`ListeningComputers.hold`). On a dock the Helms are the ones among `ShipDockedEvent.getBlocks()`, now in the station's plot; on letting go they are the Helms of the new ship (`ShipUndockedEvent.getVessel()`). `HelmBlockEntity.limited` is public so the event's name is cut as `getDockedTo()`'s is.
- **Tests.** GameTest `aDockedShipsOwnComputerHearsItDockAndLetGo` (spot 426_000, aero suite): a ship with a Helm docks at a station named `DockHelmHears`; the event is kept for the Helm, the first computer to listen hears `vr_docked` and the station's name, a second hears nothing; the clamp lets go, and a computer at the new ship's Helm hears `vr_undocked` and the same name. Fault checks: no hold on the dock, no hold on the letting go, and an empty station name each fail it.
- **Two older tests changed.** `aDockedVesselsComputerHearsOfTheDockWhenItListensAgain` and `aDockedEndIsNotKeptPastItsTime` (the docked end waits for a listener) counted one event kept at the docked Helm; there are now two, the end and `vr_docked`, so they expect "kept 2" and, in time, hear both. The first verify of this PR failed on them: they were not run beside the new test.
- **Docs.** `docs/CC_PERIPHERALS.md` (the Helm's events, and the clamp's `vr_docked`) and `docs/design/ships-and-stations.md` (the events table).
- Not seen in a client: a CC event, nothing a player sees changes.

### Decisions pending (for the owner)
- **What the ship's own `vr_docked` carries and how long it waits.** Default: the station's name (the idea's own words, and what `getDockedTo()` reads), kept ten seconds for the restarted computer, handed over once, and also told when a broken clamp lets the ship go. Changing any is a few lines in `CCEventBridge`.

### Ideas for the owner
- None.
