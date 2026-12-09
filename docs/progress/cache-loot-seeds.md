## Tests: the cache loot tests roll on spread seeds (2026-12-09, cache-loot-seeds)

- `CacheLootGameTests.aCrawlspaceCacheHoldsThreeOrFourStacksAndASchematicTwoInFive` failed in a verify of another branch with "the crawlspace caches never gave 3 stacks": it rolled the table on seeds 0 to 399, and vanilla's legacy random gives nearly the same first draws for neighbouring seeds, so the pool's roll count (its first draw) could come out the same for all 400. The rolls now take each seed through a mixing hash (`CacheLootGameTests.spread`), never 0 (which rolls from the world's own random sequence). No game code changes.
- Tests: both `CacheLootGameTests` pass on the spread seeds.
- Seen to fail: the change is to the test's seeds; the earlier fault checks of both tests (cave-cache-loot 3/3, crawlspace-cache-richer 3/3) broke the tables, which the spread seeds see the same way.
- Not seen in a client: a test only.
- Known issues: none.

## Decisions pending (for the owner)

- None.
