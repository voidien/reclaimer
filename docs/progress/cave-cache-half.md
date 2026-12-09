## Balance: an ice cave's cache holds Void Alloy or a schematic one time in two (2026-12-09, cave-cache-half)

- The owner's answer on row `n1209m-cave-cache-rare-chance`: "One in two, 50%" (it was built at one in four, cave-cache-loot). `ModRelicLootProvider.RARE_IN_ICE_CACHE` is 0.5, and the generated loot table `void_reclaimer:asteroid/ice_cave_cache` with it; Void Alloy (1 to 2) or a medium ship schematic, even odds, as before. `docs/design/machines-and-materials.md` says one in two.
- Tests: `CacheLootGameTests.anIceCacheSometimesHoldsVoidAlloyOrASchematic` now wants 42% to 58% of 400 rolls. Fault 1/1: the loot table's chance put back to 0.25 failed it (107 of 400).
- Not seen in a client: loot odds only, no text.

## Decisions pending (for the owner)

- None.
