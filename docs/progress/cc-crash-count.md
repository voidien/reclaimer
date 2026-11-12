## CC events: `vr_ship_crash` counts the blocks (CC track, item 1; the owner's answer of 2026-11-11)
- **The owner's answer to "once a tick for a ship, or once for each block?":** once a tick, with a count of the blocks broken.
- `vr_ship_crash` now carries two values: how fast the first block was hit, then how many of the ship's blocks broke that tick.
- It is told **as the tick ends**, not at the first block: `CCEventBridge` counts each `ShipCrashEvent` by ship and tells the ship's Helms once from `ServerTickEvent.Post`. A script that read only the speed needs no change.
- A block an addon keeps (a cancelled event) is not counted; a block of the world is on no ship and nobody is told, as before.
- Docs: `docs/CC_PERIPHERALS.md` (the Helm's event table), `docs/design/ships-and-stations.md` (the PR 6 line and the event table). The plan's table in `ships-and-stations.md` also names the docking and Relay events now that they exist, and says the plan is built.
- Tests: `AeronauticsGameTests.aListeningComputerHearsItsShip` (aero suite): two blocks in one tick are told once, after the tick, as speed 5 and 2 blocks; nothing is told before the tick ends; a later tick's single block is told as 1.
- **Fault checks:** 4 of 4 caught (`tools/fault.py`): the count not kept, the tick's list not cleared, the event told at the first block as well, the two values swapped. `AeronauticsGameTests` passes whole (75 tests).
- **Rides along:** `HANDOFF.md`'s CI line: the full CI ran on `76186f1c`, green in 2033 s on the T14; five code merges since, this one included, so the next run is due.
- **Known limit:** a Helm that broke off with a piece of the hull in the same tick is on a new ship by the tick's end and is not told of the crash that freed it.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point.

## Ideas for the owner
- **The Spire's `getSector()` could answer `index` too.** `vr_sector_restored` names a sector by its number from 0; `getSector()` gives x and z only, so a script has to work the number out to know whether the event was about its own tower's sector. One more field. Not built: say if you want it.
- **An idea on the list is done:** "Docking and the Relay going dark have no event of ours" was built this stretch (`ShipDockedEvent`, `ShipUndockedEvent`, `RelayPowerEvent`); the line can go when the list is next tidied.
