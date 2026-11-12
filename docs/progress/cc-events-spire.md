## CC events, PR 5: the Terraforming Spire (CC track, item 1)
- **`vr_sector_restored`** goes to every Terraforming Spire on the planet that a computer listens to, whichever tower restored the sector: the sector (numbered from 0, row by row from the north-west, as `SectorRestoredEvent` has it), then how many sectors are restored now.
- **`ListeningComputers.queueWhere(level, which, event, values)`:** an event that belongs to no one block goes to every listened-to block of the level that `which` picks. The bridge picks loaded Spires (`level.isLoaded(pos)` first, so no chunk is loaded to ask; a Spire in an unloaded chunk has no running computer either).
- `listen()` and `stopListening()` on `SpirePeripheral`.
- The event carries the sector as one number from 0, while the Spire's `getSector()` answers `column` and `row` from 1. The docs say which is which. **Idea for the owner:** `getSector()` could also answer `index`, so a script compares the two without arithmetic.
- Docs: `docs/CC_PERIPHERALS.md` (the Spire's functions and event), `docs/design/ships-and-stations.md` (the "Done, PR 5" line).
- Tests: GameTest `SectorGameTests.listeningSpiresHearASectorRestored`: two Spires each get one event with sector 6 and a count of 2; a listened-to place with no Spire and a computer that never listened get nothing; `EarthRestoration.set` and a sector already restored tell nothing; a Spire that stopped listening misses the next one.
- **In-game check still to do** (needs the client): a real computer on a Spire while a pulse finishes.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point.
