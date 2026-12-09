## Relics: a crawlspace's cache is richer (2026-12-09, crawlspace-cache-richer)

- From n1208j-cache-loot (the owner, 2026-12-09: "Richer", the numbers approved that day): the loot table `void_reclaimer:relic/cache` now gives 3 to 4 stacks (was 2 to 3) of plates, circuits, a motor or a power cell, and a medium ship schematic 40% of the time (was 25%). The amounts are no longer placeholders.
- Tests: `CacheLootGameTests.aCrawlspaceCacheHoldsThreeOrFourStacksAndASchematicTwoInFive` (default batch): 400 seeded rolls each give 3 or 4 stacks of those components, both counts seen, and 30% to 50% a schematic. `CrawlspaceGameTests` still opens a real cache.
- Seen to fail: 3/3 in the generated `relic/cache.json` (the chance back at 0.25, caught as "99 of 400 crawlspace caches gave a schematic, not about two in five"; the old 2 to 3 stacks, caught as "a crawlspace cache gave 2 stacks of components"; always 4, caught as "the crawlspace caches never gave 3 stacks").
- Docs: `docs/design/relics.md` (the crawlspace line).
- Not seen in a client: loot only; no text a player reads changed.
- Known issues: none.

## Decisions pending (for the owner)

- None.
