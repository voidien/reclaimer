## 2026-11-17: the Mag Clamp, part 3: events
The events step of the Mag Clamp (`docs/design/ships-and-stations.md`, "Mag Clamp"; build order step 6, "with the clamp's Helm key and events between").
- **`api.event.MagClampEvent`**, shaped as the tug's `RockTowEvent`: `Lock` (cancellable) is posted in `MagClampBlockEntity.lock` once the clamp found another vessel's solid block at its face and before the joint is made; cancelled, nothing is joined and the clamp reads the new status `REFUSED` (message "The clamp was kept from locking on.", CC `getStatus` "refused"), and it pulls nothing while that vessel touches it. `LetGo` (told only) carries a `Reason`: `RELEASED` (turned off), `BROKEN` (`broken()`), `LOST` (the held vessel removed for good, the clamp carried to another level, or the vessel no longer at the face after a load). A hold made again after a load fires nothing; an unload is no let-go.
- `docs/design/extension-points.md`: the event's row, and `MagClampEvent.LetGo.Reason` under "Fixed sets".
- Built before the Helm key (the other half of "the clamp's Helm key and events"), because the T14's Helm PRs were landing in `HelmBlockEntity` the same hour.

Tests: GameTest `MagClampGameTests.aMagClampTellsOfItsLocksAndAListenerCanRefuseOne` (batch `mag_clamp`: a refused lock, then a lock, a release and a break, each told in order with the right vessel and reason) and a loss check added to `aMagClampLetsAShipRemovedForGoodGoAsLost`; the test listener (`TestEventListeners.REFUSE_MAG_LOCK`) refuses every clamp on a ship named `vr_test_refuse_mag_lock`.
Seen to fail (`tools/fault.py`, 4 of 4 caught): a cancelled lock that locks anyway, a broken clamp told as released, a loss told as released, and no let-go posted at all.
Filters run: `MagClamp`, 8 of 8.
Known: computers listening to a clamp hear nothing new (no `vr_mag_locked` yet), as a CC event was not asked for.
Not seen in a client: the one new line is the "refused" message on use, which only an addon or a test listener can bring about; the message path is the one every other status takes.
