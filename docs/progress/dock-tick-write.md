## Ships: the mod's own write no longer fails in the tick a ship docks (dock-tick-write, 2026-12-25)
- **The bug:** a ship emptied by a dock, or by its last block broken, stays on Sable's list until the next tick, and Sable can't write it ("Body has been removed"). The game's autosave has taken such ships off first since 2026-12-01 (`ship/ShipSaveGuard`); our own write of the ships (`WorldWrites.vessels`) did not, and failed whole.
- **What a player met:** a chest that would not be lifted or set down in that tick; and one who got up from a seat by logging out in it had no ship written with them, so a crash before the next save could put the two out of step. Rare: it takes both in one tick (1/20 s).
- **Fixed:** `WorldWrites.vessels` runs the same guard first.
- **Found by** `LifterShipGameTests.aChestIsLiftedFromADeckAndSetDownOnIt`, which failed once in the full Aeronautics suite ("lifting said NOT_SAVED") as another test's shuttle docked in the same tick. So that test's one failure was this bug, not a flaky test.
- Test: `ShipSaveGameTests.aVesselDockedInTheTickOfAWriteDoesNotStopIt`; the guard taken out fails it.
- Not seen in a client: nothing to see.
- Known issues: none new.
