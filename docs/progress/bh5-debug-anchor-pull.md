## Black holes Phase 5, PR 4: debug anchor says the black hole's pull and what holding against it costs (2026-11-29)
- **What changed (a debug aid, decided alone):** `debug anchor` gains a line after the stops (`StationAnchorBlockEntity.pullLine`, worded by `AnchorRules.pullWords`): the black hole nearest the station's middle (`BlackHolePull.nearest`), how hard it pulls there in b/s², how far out that is in blocks and edge radii and in which band (`OrbitRules.band`, as `debug orbit` names it), what holding has cost a tick beyond the upkeep of late (`holdCostPerTick`, PR 5) against this Anchor's share, and how long the reserve lasts with that cost (`secondsLeft`, what the low-reserve warning says) and on the upkeep alone. Outside every reach: "Black hole: none pulls the station". `docs/debug-commands.md`'s `debug anchor` row says so.
- **Tests:** `AnchorRulesTest.debugAnchorsBlackHoleLineSaysThePullTheBandAndBothTimes` (the wording, and "for ever" for a reserve nothing drains). GameTest `AnchorBlackHoleGameTests.anAnchorsTimeLeftCountsABlackHolesPull` now reads `debug anchor` the same tick and checks the line names the pull, the distance, the band and both times as worked out from the station there. RESULTS
- **Fault checks (`tools/fault.py`):** FAULTS
- Not seen in a client: a debug command's text, read by the GameTest; no player text.

## Decisions pending (for the owner)
- None.
