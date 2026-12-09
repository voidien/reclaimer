## Asteroids: an ice cave's cache sometimes holds Void Alloy or a schematic (2026-12-09, cave-cache-loot)

- From n1209c-cache-loot (the owner, 2026-12-09): "A medium wreck's stores" and "Add a chance of Void Alloy or a schematic". The loot table `void_reclaimer:asteroid/ice_cave_cache` keeps its medium wreck's stores and gains a second pool: one time in four (`ModRelicLootProvider.RARE_IN_ICE_CACHE`, 0.25) it gives Void Alloy (1 to 2) or a schematic (a medium ship's, as a crawlspace cache's), even odds between the two. A datapack changes it by overriding the table.
- Tests: `CacheLootGameTests.anIceCacheSometimesHoldsVoidAlloyOrASchematic` (new class, default batch): 400 seeded rolls of the table each give at least 3 stacks of stores, Void Alloy and a schematic each show, and the rolls with either number between 17% and 33%.
- Seen to fail: 3/3 in the generated `ice_cave_cache.json` (the chance at 0.6, caught as "240 of 400 ice caches gave Void Alloy or a schematic, not about a quarter"; the schematic entry made Void Alloy, caught as "no ice cache in 400 gave a schematic"; the stores' fewest rolls at 1, caught as "an ice cache gave only 1 stacks of stores").
- Docs: `docs/design/machines-and-materials.md` ("Hollow asteroids and crystals").
- Not seen in a client: loot only; no text a player reads changed.
- Known issues: none.

## Decisions pending (for the owner)

- (n1209m-cave-cache-rare-chance) Balance: the chance an ice cave's cache also holds Void Alloy or a schematic is 25%, even odds between the two, Void Alloy 1 to 2. Default: 25%.
