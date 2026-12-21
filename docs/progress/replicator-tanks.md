## 2026-12-21: The Replicator pays from Dust Tanks nearby (`replicator-tanks`)

The owner's answer of 2026-12-21 (`n1221b-tank-to-replicator`): "Your Replicator pays from Dust Tanks within 8 b, after your own store."

- Looks changed: scene:arena-drone (not this change: the Drone body's legs a frame further on in their idle swing, 0.117% of the sheet along the model's edges, as in `first-fall`; known issue `look-arena-drone-idle-swing` filed for a root-cause fix)
- `replicator/NearbyDust` finds every dust store block (`DustSources.BLOCK`: a Dust Tank, a Matter Extractor's store, an addon's) within the new config `replicator.tankRange` (8 blocks, 0 turns it off) of the body, nearest first, reading loaded chunks only.
- `replicator/TankShares` (pure): the pool a price is chosen from (body and stores together) and the split: the body pays each kind up to what it holds, then the stores in order.
- `Replicator.queue` chooses the price from the pool and pays the split (each store's share checked with `simulate` first, so nothing is taken when one would refuse). Blueprints pay the same way.
- A cancel refunds into the body as before; what the body has no room for goes back whole, each kind, into the nearest store that takes it.
- The Replicator screen counts the same stores (once a tick, from the client's copy of each tank), so Replicate is offered, and the cost lines read, by body and tanks together.
- Docs: `docs/design/replicator-and-tools.md`.
- Tests: unit `TankSharesTest` (3); GameTests `ReplicatorTankGameTests.theReplicatorPaysFromItsOwnStoreFirstThenTheNearestTankAndACancelFillsItBack`, `aTankOutOfRangePaysNothing`.

Client look: (2026-12-21, test client, the `first_dust` milestone granted, body at 0 of every kind) with no tank near, the Replicator's Body Blueprint read "Needs more: 2 Metallic, 3 Silicate." and Replicate was greyed; with a Dust Tank holding 40 Metallic and 40 Silicate beside the body, the same row showed both costs as affordable, the "Needs more" line was gone and Replicate was lit.

## Decisions pending (for the owner)
- `n1221f-replicator-any-store` (decided alone): any dust store block pays, a Matter Extractor's store included, as a Fabricator draws from any; a Dust Tank only would need a new tag.
- `n1221f-replicator-tank-range-config` (decided alone): the 8 blocks are a config number, `replicator.tankRange`.
- `n1221f-idea-replicator-ship-tanks` (idea): tanks aboard a ship the body stands on are not looked at yet.
