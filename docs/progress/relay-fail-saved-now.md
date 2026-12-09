## Railguns: a Cargo Relay that fails is written to the disk at once (2026-12-09, relay-fail-saved-now)

A must-fix from the review of `relay-wear` (4a78951bd). `CargoRelays.wear` only set the relays' list when a relay wore to 0, so the failure reached the disk at the next save, up to five minutes on. Meanwhile the crate that failure sends adrift (`RailgunFlights.lost`) can reach the disk with its chunk's unload: a gun in deep space firing to an Earth Catcher, the player on Earth, the gun's chunk let go once the 40-tick ticket ends. A crash then brought the relay back with life left and Earth's list back with the flight on its way, so the flight went on to `arrive()` and the Catcher took the cargo (or a crate came down on Earth) while the same items sat in the drifting crate in deep space: a duplicate.

- **Fix:** `wear` writes deep space's level data at once (`Links.saveLevelDataNow`) when a relay goes from live to failed (`CargoRelays.failed`). It runs in deep space's level tick, before flights step in the server's tick, so the failure is on the disk before the crate is made. Wear that fails nothing is still not written at once.
- **Tests:** the restart pair `aCrateLostWithItsRelayIsNotDoubledByACrash` now wears the relay out through `CargoRelays.wear` (it took it away with `forget` and wrote deep space whole, so the failed state always reached the disk with the crate) and lets the crate's 3 x 3 chunks go, so only their unload writes the crate before the crash; the After half reads the relay back as failed and finds one crate, by the flight's id. `CargoRelayTest.onlyARelayGoingFromLiveToFailedCountsAsAFailure` (unit).
- Seen to fail: 2 of 2 faults caught (`tools/fault.py`): the new save call taken out (the restart pair: "the relay came back as [... life left]", read back live after the crash), and `failed` counting any relay that was live (unit).
- Docs: `docs/design/ships-and-stations.md` (Wear).
- Known issue added (`docs/known-issues/relay-fail-saved-now.md`, Ships and stations): an emptied crate is not remembered, as `RailgunFlights.onLevelSave` drops a settled flight after that save wrote the list (the review's should-fix; its own PR).
- Left: wear is counted twice after a crash: every `saveLevelDataNow(space)` (a launch, a relay failing, a flight) writes the relays' wear while level.dat's game time rolls back to the last autosave, so the once-a-minute wear runs again over the same minutes (the old javadoc's "a minute back" had it the wrong way round).
- Left: under `/tick freeze`, time standing on a multiple of 1,200 wears relays every tick (`CargoRelays.onLevelTick`; a `tickRateManager().runsNormally()` guard would stop it).
- Left: `CargoRailgunBlockEntity.fire()` posts `RailgunFiredEvent` before its `catcherLevel == null` check, so an addon hears a shot that then answers `out_of_range`.
- Not seen in a client: no text a player reads changed.
- Ref: the review of relay-wear (4a78951bd).

## Decisions pending (for the owner)

- None.
