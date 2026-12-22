## 2026-12-22: Shield Cells from a Fabricator (`shield-cell-fabricator`)
- A Fabricator makes Shield Cells (the owner's ask of 2026-12-22): two for the Replicator's dust (120/90/60/90) and a Void Alloy, in the same 60 seconds, behind the same milestone, Restoration. It pays from linked storage and takes standing orders and computers' jobs, as with every recipe of its own. Shield Pylons stay with the Replicator.
- A Fabricator runs crafting recipes and recipes of its own, never the Replicator's, so this is a recipe of its own (`fabricator/shield_cell`); one place in the datagen gives both their price. A pack that changes one changes the other itself.
- Tests: `FabricatorGameTests.aFabricatorMakesShieldCellsAtTheReplicatorsPrice` (the two recipes agree, locked before Restoration, two cells out, no Shield Pylon there).
- Not seen in a client: a new row in a list that shows every recipe of its kind.

## Decisions pending (for the owner)
- (n1222y-q-shield-cell-energy) the body energy two cells take in a Fabricator. Built: 90, what the Replicator spends in its 60 seconds. Others: 200, as the Jump Drive takes; 60, as a Superconductor. Recommended: keep.
