## Tests for an Anchor's block going: broken, or its station set down (2026-11-15)
- A Station Anchor lets its station go as its block goes, broken or moved as the station is set down (`StationAnchorBlock.onRemove`, `StationAnchorBlockEntity.letGoRemoved`; the copy set down in the world stays quiet, `AnchorHold.toldLetGo`), but no test did either (a known issue from Station Anchor A2, part one). Two GameTests (main suite):
  - `AnchorHoldGameTests.aBrokenAnchorLetsItsStationGo` (X 6_600): a charged Anchor takes hold of its deck, the block is broken, addons hear one `ShipLetGoEvent` (not an empty reserve's), and the deck drifts with the next push.
  - `aHeldStationSetDownLetsGoOnce` (X 6_800): a held station set down (`StationAssembly.disassemble`) is told as one let-go, and the Anchor set down in the world holds nothing.
- Tests only; no game code.
- Docs: `docs/design/ships-and-stations.md` (A2, the hold).

## Known issues
- This settles most of the known issue "No test of a broken Anchor's let-go, of a station set down, of two Anchors on one station, or of the upkeep over the block limit in the game"; two Anchors on one station has its test (`twoAnchorsShareOneUpkeep`). The upkeep over the block limit in a running game is still untested (the block count is taken every ten seconds, and the unit test covers the number).
