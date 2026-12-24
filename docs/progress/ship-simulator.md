## 2026-12-23: a ship simulator in the unit tests (`ship-simulator`)
- The owner's Build it (`n1223e-idea-ship-simulator`): `DamagedShipsTest` takes four random jets off 2,000 ships of the ship scene's shape, leaves each spinning with the RCS lock and the dampener on, and counts after 30 s how many still spin and how many the stopping sent away. It fails when a steering change leaves more than today's: 502 spinning and 482 drifting. Under a second to run.
- It can tell steering apart: with the correction reckoned by the weaker way round, as before `one-way-turn`, 665 spin and 524 drift.
- Tests: itself. Known issues: none. Not seen in a client: no game code.
