## A test for a station over the Anchor's block limit (2026-11-15)
- A station over config `station.anchorMaxBlocks` costs its Anchor more upkeep, by the share it is over (`AnchorRules.upkeep`), but only the unit test checked the number. `AnchorHoldGameTests.aStationOverTheLimitCostsMoreToHold` (main suite, X 7_000, a batch of its own since it sets the limit and puts it back): with the limit at half the deck's blocks, the Anchor says, and pays each tick, the base times one plus the over-drain.
- Tests only; no game code.
- Docs: `docs/design/ships-and-stations.md` (A2, the hold).

## Known issues
- With anchor-broken-test, this settles the known issue "No test of a broken Anchor's let-go, of a station set down, of two Anchors on one station, or of the upkeep over the block limit in the game".
