## CC events, PR 8: the Relay (CC track, item 1)
- `vr_relay_online` (no values) and `vr_relay_offline` (the reason) go to the computers listening to a Relay, from `RelayPowerEvent`.
- `listen()` and `stopListening()` on `RelayPeripheral`.
- Docs: `docs/CC_PERIPHERALS.md` (the Relay's functions, events and a backup-generator script), `docs/design/ships-and-stations.md` (the "Done, PR 8" line).
- Tests: GameTest `RelayGameTests.aListeningComputerHearsItsRelay`: two computers listen through CC's own peripheral object and a third does not; both hear the Relay come online; one stops; the other hears it go dark with `unpowered`; the third hears nothing. `CCPeripheralGameTests.theRelayIsAPeripheral` now asks for `listen` and `stopListening` too.
- **This ends item 1 of the CC track** (computer events) but for `vr_fabricator_queued`, which needs a moment after the queue, and the events that wait for items 2, 4 and 7.
- **In-game check still to do** (needs the client): the backup-generator script beside a Relay whose power is cut.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point in this half.

## Decisions pending (for the owner)
- **`vr_relay_offline`'s reason is always `unpowered`.** The plan's table gave two reasons, unpowered and storm. In the code a storm thins the links that pass through a Relay and never darkens one, so there is nothing to tell for a storm. Default taken: keep the reason value, always `unpowered`, so scripts need no change if a second reason comes. The other ways: drop the value, or have storms really darken unshielded Relays (a gameplay change, yours to make).
