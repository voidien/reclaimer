## CC events, PR 6: the Helm (CC track, item 1)
- **The events of a ship go to every Helm built into it** that a computer listens to. A Helm on no ship hears nothing.
  - `vr_ship_hit`: how fast the two were closing (blocks a second), then the share of the stop this Helm's ship takes. Both ships' Helms are told; the other ship's get one minus the share. Heard at the lowest priority, so the share is what the listeners left. `ShipHitEvent` fires just before a physics step, where a handler may change nothing but the event: the bridge only queues a computer's event.
  - `vr_ship_crash`: how fast the first broken block was hit. **Once a tick for a ship**, not once a block as `ShipCrashEvent` comes. A block an addon keeps (a cancelled event) tells nothing, and a block of the world that a ship broke is on no ship, so nobody is told.
  - `vr_ship_rested` and `vr_ship_resumed`: no values. A return an addon cancelled is not told.
- `Ships.idAt(level, pos)`: Sable's id for the ship a block is part of, so `compat/cc` names no Sable type.
- `listen()` and `stopListening()` on `HelmPeripheral`.
- Docs: `docs/CC_PERIPHERALS.md` (the Helm's functions, events and an alarm script), `docs/design/ships-and-stations.md` (the "Done, PR 6" line).
- Tests: GameTest `AeronauticsGameTests.aListeningComputerHearsItsShip` (aero suite): a real assembled ship with a Helm, and the four events posted as the ship layer posts them. It hears its own ship's rest, return, a hit against the world (share 1), a hit from a ship that takes a quarter (share 0.75) and one crash for two blocks in a tick, in order; nothing for another ship's events, a cancelled return, a kept block, a world block; a Helm in the world hears nothing; the next tick's crash is told again.
- `WarmRuns.SESSION_STATE` names `CCEventBridge` now: it keeps the tick of each ship's last crash told and clears it when the server stops (`WarmRunsTest` caught the missing name).
- **Fault checks (`tools/fault.py`), each caught by the test:** the Helms of every ship told, whichever ship it was; the other ship given the same share, not the rest; a crash told for every block; a cancelled return told; `listen` answering `false`.
- `AeronauticsGameTests` (aero, 75 tests) and `CCPeripheralGameTests` (main, 32 tests) pass whole.
- **Rides along (docs):** `HANDOFF.md`'s CI line: the full CI ran on 8048fea9 on the T14, green in 1945 s; five code merges since (the Anchor's chest, its screen, the hard-landing event, the Anchor exhibit, this one), so the next run is due.
- **Not tested:** the events as the ship layer itself posts them in a real collision (its own tests cover when they fire).
- **In-game check still to do** (needs the client): the alarm script on a ship that is flown into a rock.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point; nothing in `ship/motion` changes.

## Decisions pending (for the owner)
- **`vr_ship_crash` once a tick for a ship, or once for each block?** Default taken: once a tick, with the first block's speed, because a hull losing hundreds of blocks would fill a computer's event queue (CC drops what does not fit) and push the ship's other events out. The other way is one line in `CCEventBridge.onShipCrash`; a middle way would add the count of blocks, which needs the event held until the tick ends.
