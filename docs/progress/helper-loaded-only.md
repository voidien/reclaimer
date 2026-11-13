## Helper drones never load a chunk to read a link (i117, 2026-11-13)
- The approved rule (i117): any block lookup a drone makes outside its own cell checks `isLoaded` first. The scans already did (`canFlyThrough`, `isRock`); two lookups did not:
  - taking and giving cargo read the link's inventory with `getCapability`, which reads the block and so loads, or generates, its chunk. Both now go through `HelperDrone.inventoryAt`, which is null for a chunk that is not loaded;
  - the dig particles read the rock whenever one was set, even after `isRock` had said it was gone or unloaded this tick. They now show only while `rockFound`.
- In practice a drone is next to the block when it does either, so the chunk is nearly always loaded: this closes the gap rather than fixing a seen bug.
- The rule, with the three tests that hold it, is in a new area file, `helper/CLAUDE.md`, and `CLAUDE.md`'s list of area files names it. `docs/design/plans.md` (the steering bullet) says a link's inventory is read the same way. Its line leaves `docs/approved-ideas.md`.
- Test: `HelperDroneGameTests.aDroneReadsNoInventoryInAChunkThatIsNotLoaded` (a chest in a loaded chunk is an inventory; a far chunk is none, and is still not loaded after looking).

## Decisions pending (for the owner)
None.
