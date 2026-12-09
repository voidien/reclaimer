## CC: a Railgun lists the Catchers it can reach; an arrival names its relay (2026-12-09, relay-cc)

From the Create plan (`create-plan.json`), after `railgun-cross-dimension`; the owner's answer of 2026-12-07 (row n1207b-relay-cc: "Railgun lists reachable relays; arrival names the relay").

- **`getReachable()`** on a Cargo Railgun (`RailgunPeripheral`; not on a Catcher): a list of tables, its own Catcher when it is in this world and in reach, then the Catcher of each live Cargo Relay launched for this gun. Each has `dimension`, `x`, `y`, `z`, `linked` (the Catcher it is linked to now) and, through a relay, `relay` (the relay's id). A relay for another gun, or one worn out, is left off.
- **`vr_railgun_arrived`** gains a second value after `caught`: the id of the relay the crate came down through, or nil for a shot in one world. It comes from `RailgunArrivedEvent.relay()`, new (the old constructor stays, with no relay), set from the flight's relay in `RailgunFlights`.
- Tests: `CCRailgunRelayGameTests.aRailgunListsWhatItReachesAndAnArrivalNamesItsRelay` (the function offered on the gun, not the Catcher; nothing listed unlinked; its own Catcher and the relay's listed with the right fields while a relay for another gun and a worn-out one are not; linked through the relay; a shot through it tells the Earth Catcher's computer the relay's id). The two arrival tests of `CCPeripheralGameTests` now read four values, the last nil.
- Seen to fail: 7 of 7 faults caught (`tools/fault.py`): a worn-out relay listed, a relay for another gun listed, `linked` always false, the own Catcher left off, the flight's relay dropped from the event, the `relay` field left off, and an empty word for no relay in the event.
- Docs: `docs/CC_PERIPHERALS.md`, `docs/design/ships-and-stations.md` (CC events table, Cargo Relay "CC"), `docs/design/extension-points.md` (`RailgunArrivedEvent`).
- Not seen in a client: no text a player reads.

## Decisions pending (for the owner)

- n1209m-relay-cc-names (open): the CC names: `getReachable()` with `dimension`, `x`, `y`, `z`, `linked`, `relay`; the relay's id as the 4th value of `vr_railgun_arrived`. Options: keep (recommended); `getRelays()` listing only the relays; the relay also on `vr_railgun_fired`.
- n1209m-da-relay-cc-own-catcher (decided alone): the list also carries the gun's own Catcher in this world (no relay), and only that one, since no list of a world's Catchers exists to search; why: a dispatch script then reads every Catcher the gun serves from one call.
