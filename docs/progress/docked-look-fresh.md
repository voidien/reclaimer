## 2026-12-22: Ships, a station knows a docked vessel's storage at once (`docked-look-fresh`)
- A station's storage is looked through at most once a second. A vessel that docked just after a look was unknown until the next one, so for up to a second a Fabricator aboard it could put what it made into the station's chests, where it stayed when the vessel left. The kept look is now dropped as the vessel docks (`StorageLinks.onDocked`, on `ShipDockedEvent`, before any other listener); the same goes for the dust tanks (`DustLinks.forget`).
- Undocking needed nothing: the vessel's blocks are gone from where the look had them.
- Tests: `StationGameTests.aDockedVesselsStorageCountsForTheStationsFabricator` now looks the station through, docks and looks again in the same tick, for a chest and for a Dust Tank.
- Seen to fail: 2 of 2 faults, each by that test: with no `StorageLinks.onDocked` the Fabricator did not know the vessel's chest in the tick it docked, and with no `DustLinks.forget` it knew the chest and not the Dust Tank.
- Not seen in a client: nothing drawn changed.
- Known issues: none new; `docked-look-late` is fixed.
