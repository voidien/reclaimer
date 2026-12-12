## Debug: `relic build` says where a wreck's cache and heavy parts are (2026-12-12, relic-build-says-where)
The owner's "Build it" on `n1212b-idea-relic-build-says-where` (2026-12-12): a look at a wreck's crawlspace spent ten minutes probing blocks for its tunnel.

- `/void_reclaimer relic build <design>` now follows its "built at" line with one line for the crawlspace's cache ("  crawlspace cache at x, y, z") and one for each heavy part ("  heavy part Engine Assembly at x, y, z"), from the new `Relics.landmarks(entry, blocks)` (the block holding the design's crawlspace loot, and each block of the design's `heavyParts`).
- Tests: GameTest `CrawlspaceGameTests.aBuiltWrecksLandmarksAreItsCacheAndHeavyParts`: an ark with its crawlspace names one cache and every heavy part, nothing else. Fault (heavy parts left out of the landmarks): baseline green, caught ("1 landmarks for 1 cache and 2 heavy parts").
- `docs/debug-commands.md`, the `relic build` row.
- Not seen in a client: a debug command's chat lines; the trial of the same lines in the running client (look-rest-1212b) found a transport's tunnel in one step.

Closes: n1212b-idea-relic-build-says-where

Known issues: none.
