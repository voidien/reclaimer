## Railguns: a Cargo Railgun fires through its Cargo Relay to a Catcher in the other world, both ways (2026-12-09, railgun-cross-dimension)

From the Create plan (`create-plan.json`), after `cargo-relay-payload`; the owner's answers of 2026-12-07 (rows n1207b-relay-*).

- **Linking:** a Sensor Card links a railgun to a Catcher in the other world only while a live relay launched for that pair is in orbit (`CargoRelays.linking`, `CargoRelay.live`: life left, or one that never wears). Without one it says "That Catcher is in another world: launch a Cargo Relay for this railgun and Catcher first" (was "That Catcher is in another world"); with one, "Linked through the Cargo Relay in orbit".
- **Firing:** through a live relay the railgun fires whatever the distance (no relay: `out_of_range`, as before; no new state word for CC). A shot costs what any shot does and flies as long as one to the gun's full reach (open question below). `CargoRailgunBlockEntity.relay()` names the relay.
- **The flight** carries the relay's id (`RailgunFlight.relay`, an optional field, so a flight saved before reads back with none) and is kept with the **Catcher's** level from launch, written to that level's disk at once. So it arrives, settles, is caught only once and survives a crash there by the rules of `railgun/CLAUDE.md` with no change to them. No storm knocks it and `RailgunFlights.knock` leaves it alone: its line lies in two worlds (where a failed relay's crate drifts is `relay-wear-warning`'s).
- Tests: `RailgunRelayGameTests` (each way, space to Earth and Earth to space: refused with no relay, with a relay for another Catcher and with a worn-out one for this pair; linked and fired with one; the flight in the Catcher's world with the relay's id and the full-reach time; not knocked; caught; and the relay id survives a save while a plain flight saves none). Restart pair `aCrateThroughARelayOutlivesACrash` (CI's restart list): the gun's chunk saved empty and the crash leave the flight in Earth's list with its relay. `CargoRelayTest.aRelayWorksWhileItHasLifeOrNeverWears`.
- Seen to fail: 7 of 7 faults caught (`tools/fault.py`): the relay check in `blocked()`, the flight kept in the gun's world, a relay flight knocked, the relay dropped from the codec, the card linking with no relay, a worn-out relay counted live (GameTests), and `live()` taking a life of 0 (unit).
- Docs: `docs/design/ships-and-stations.md` (Cargo between deep space and Earth).
- Not seen in a client: two Sensor Card messages (one reworded, one new); owed to the stretch's batch client look.
- Not done: the agreed independent review of a save-order change; this lane has no way to spawn one, so the session that spawned it should run it before or after the merge (it was in the plan's tests line).

## Decisions pending (for the owner)

- n1209m-relay-shot-time (open): a crate through a relay flies as long as a shot to the gun's full reach. Options: keep (recommended); a config time of its own; at once.
- n1209m-relay-no-storm (open): no storm knocks a relay's crate. Options: keep (recommended); deep space's storms knock it, drifting from the relay's side; either world's storms.
- n1209m-da-relay-flight-home (decided alone): a relay's flight is kept with the Catcher's world from launch; why: every save-order rule of the railgun then holds through the code that already keeps it.
