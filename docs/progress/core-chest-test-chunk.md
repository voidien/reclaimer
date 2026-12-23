## 2026-12-22: Tests, the Core chest's test no longer depends on when the Core looks at its chunks (`core-chest-test-chunk`)
- `CoreChestGameTests.theCoresChestGrowsWithItsStation` failed once in a full run: `debug stations` said "keeps 1 chunk loaded" and the test's line did not. A Station Core looks which chunks to keep once in a hundred ticks, on a tick worked out from its place, so whether the look fell in the test's wait of twelve ticks was chance (about one run in eight). The fault is as old as the kept chunks (2026-12-21).
- The test now makes the Core look (`StationChunks.tickCore`) before it reads the line, in the world and assembled, and asks for the kept chunk in both.
- Seen to fail: 1 of 1: the readout without its kept chunks.
- No player sees any of it.
- Known issues: none.
