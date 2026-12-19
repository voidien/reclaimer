## Tests: rtick-watch-count, the farming-aboard GameTest counts the vessel's random ticks with the watch (2026-12-18, rtick-watch-count)

The owner's Build it on `n1218h-idea-rtick-proxies` (the Running page, 2026-12-18): the test that reads farmland moisture as a stand-in for random ticks asserts `debug randomtick watch`'s real count instead.
- `ShipRandomTickGameTests.aVesselsBlocksRandomTickWithAPlayerNearAndNotWithoutOneLikeTheWorlds` (aero): the vessel's farmland is counted by a `RandomTickWatch` in both halves. With a player near, the count must be above 0 and the farmland must have dried by exactly it (the eighth tick makes it dirt, which never random ticks, so the real count stops at eight too; a cap there would hide a count of other blocks' ticks), the moisture now only a cross-check. With no player near, a second watch must arm and count 0. Before, both halves read the moisture, which stops counting at eight and says nothing if the block is no longer farmland.
- The world's farmland, the control, still counts by its moisture: one watch runs at a time.
- Closes: n1218h-idea-rtick-proxies
- Faults caught: see the ship's line (`tools/ship.sh --faults`): the watch counting nothing, and the watch counting every block's tick in the level.
- Not seen in a client: test only.
- Old wording: none.
- Left: nothing.

## Decisions pending (for the owner)
- (n1218h-da-rtick-control) Only the vessel's farmland moved to the watch; the world's control farmland still counts by moisture, since one watch runs at a time and the control only has to show the world ticks at all. Test implementation, decided alone.
