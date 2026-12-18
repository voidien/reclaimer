## Cargo Railgun: a settled flight leaves the disk with the save that drops it (2026-12-17)

Known issue `relay-fail-saved-now`: `RailgunFlights.onLevelSave` dropped a settled flight (caught, crashed or adrift for `SETTLE_TICKS`) in `LevelEvent.Save`, which NeoForge fires after the save has written the level's data, so the list on the disk kept the flight until the next save. A crash after the player emptied the crate (or after its chunk unloaded empty) brought the flight back, which made a full crate again or let a Catcher take the cargo again.

- `RailgunFlights.onLevelSave`: after a drop, the level's data is written again at once (`Links.saveLevelDataNow`, as `launch` does). The drop is as safe as before: a settled flight's crate was written by an earlier save (the `SETTLE_TICKS` reasoning). One extra write of the level's data at a save that drops a flight; no format change.
- GameTest `RailgunRelayGameTests.aSettledFlightLeavesTheDiskWithTheSaveThatDropsIt` (a batch of its own): a settled flight written to the disk, the save event fired, the flight gone from the list and from the file; the fault (no write) caught (`tools/ship.sh --faults`).
- No reviewer: a one-line write in the pattern `launch` already uses; the saved format is unchanged.

Tests: `RailgunRelayGameTests.aSettledFlightLeavesTheDiskWithTheSaveThatDropsIt` (new).

Not seen in a client: no player text changed.

## Decisions pending
- None.
