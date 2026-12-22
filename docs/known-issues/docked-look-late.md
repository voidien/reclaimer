area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
reachable: unchecked

For up to 20 ticks (`StorageLinks.ABOARD_TICKS`) after a vessel docks, a station's kept look at its storage (`StorageLinks.aboard`) does not know the vessel: its chests are missing and `dockedAt` is empty, so `StoragePut` takes both sides of the clamp for one. A Fabricator aboard the vessel that puts its output into storage (it pushes every 5 ticks) can then fill the station's chests, against own side first, and the goods stay there when the vessel leaves. Found by reading, not seen in a test. The kept look is older than the put order. A fix: drop the ship's entry in `ABOARD` on `ShipDockedEvent` and `ShipUndockedEvent`. (storage-put-order, 2026-12-22) (`docked-look-late`, 2026-12-22)
