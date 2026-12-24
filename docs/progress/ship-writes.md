## 2026-12-23: a ship just built, taken apart or through the portal outlives a crash (`ship-writes`)
- **A server crash within 5 minutes of putting a ship together lost the ship with everything in it.** Shown by a test on the code before: a ship with 8 diamonds in a chest, crashed after its chunk was written, came back as 0 aboard and 0 in the world. A crash after a portal crossing put the ship back where it came from while its crew was on Earth.
- Now it is written at once (within a second), whichever side has the blocks now first (`link/ShipWrites`), at most once in 5 seconds for the whole server.
- What stands on a ship is written with it: glue, item frames, chest carts and running contraptions. Loose rock is left out, as it comes and goes with every flight.
- Existing worlds load as they are: only when things are written changed, not what.
- Known issues: `portal-crossing-crash-ship-back` fixed and deleted.
- Tests: `ShipCrashSaveGameTests` (`aShipJustPutTogether`, `aShipJustTakenApart`, `whatTurnsOnAShip`, `aShipsPlot`), `PortalRiderGameTests.theShipThroughThePortalOutlivesACrash`, each a restart pair that crashes the server; `ShipWritesTest`.
- Not seen in a client: nothing to see; no screen or text changed.
