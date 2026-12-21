## 2026-12-21: Collecting drones fill a Dust Tank (`drone-tank`)

The owner's answers of 2026-12-21 (`n1221b-drone-tank-link`, `n1221b-drone-tank-or-owner`): drones gather while the player is away.

- **Linking:** sneak-use the Helper Drone item on a Dust Tank (any block offering `DustSources.BLOCK`) sets it as the collector's destination ("Dust Tank set: ..."); a collect point set before or after keeps it. A ferry or a miner keeps its old way (its destination). A collect point set on links whose destination is a loaded block that is no tank (a ferry's chest) drops that destination.
- **Delivery:** full, a tank-linked collector flies to the tank and gives what fits of each kind (`DustSource.give`, all or nothing, so the new pure `TankDelivery.mostThatFits` halves down to what fits). Its owner never gets the dust, near or not.
- **Waiting:** a full tank, or one in an unloaded chunk (`HelperDrone.dustTankAt` reads only loaded chunks), makes the drone wait at its point and tell its owner once: "A full Helper Drone waits at its collect point: its Dust Tank is full or not loaded." A destination that is loaded and no tank (broken) counts as none, so the owner gets the dust as before; a collector saved with an old chest destination therefore works as it did.
- **Shown:** the status word `to_tank` ("Bringing dust to its Dust Tank. Holding ..."), the link marks head to the tank, and the item tooltip says "Collect dust at: ... (brought to its Dust Tank)" and "Dust Tank: ...". CC's `getDrones` already lists `destination`.
- Docs: `docs/design/plans.md`, helper drones (collecting).
- Tests: unit `TankDeliveryTest` (3); GameTests `HelperCollectGameTests.aCollectorLinkedToADustTankFillsItNotItsOwnerAndWaitsWhenItIsFull` (also a drone whose tank's chunk is unloaded waits and never loads it) and `aSneakUseOnADustTankLinksACollectorAndAFerrysChestIsDropped`.

Client look: in the test client, a sneak-use on a Dust Tank showed the action bar "Dust Tank set: 23610 205 19990. Now sneak-use it in the open where it should gather."; a collector's tooltip read "Collect dust at: 23600 205 19980 (brought to its Dust Tank)" and "Dust Tank: 23610 205 19990" (`/vrphoto tooltip`). A drone linked to a tank before its collect point still reads as a ferry ("From: not set (sneak-use on an inventory)", "To: ...") until the point is set, as an incomplete link always has.

## Decisions pending (for the owner)
- `n1221f-drone-tank-words` (decided alone): the wording of the four new lines and the tooltip.
- `n1221f-cc-collect-tank` (question): whether CC's `setCollect` on a Charging Pad should take an optional Dust Tank position (a CC surface change, so the owner's call).
