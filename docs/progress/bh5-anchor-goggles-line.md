## Black holes Phase 5, PR 7: the Anchor's goggles say what holding against a pull costs (2026-11-29)
- **What changed:** a Station Anchor's goggles and Jade lines gain "Holding against a pull: 13 FE/t more" under its state line while holding has cost anything beyond the upkeep of late (`StationAnchorBlockEntity.holdCostShown`, the whole FE rounded up that the screen's slot shows, PR 5; `holdCostLine`, lang key `goggles.void_reclaimer.station_anchor.hold_cost`), and none otherwise. The cost goes to clients in the update tag (`anchor_hold_cost`). The Anchor now checks its own lines once a second and sends a block update when they change: the once-a-second check of `StationGoggles.tick` counted only the station's lines (name, size, Replicator speed), not the Anchor's state line, its reserve percent or the new cost. The menu's `HOLD_COST` slot reads `holdCostShown` too.
- **Decided alone (wording):** the line's words, "Holding against a pull: %s FE/t more"; a steady push costs the same and shows under the same words. Row `n1129f-da-anchor-goggles-cost`.
- **Tests:** GameTest `AnchorBlackHoleGameTests.anAnchorsTimeLeftCountsABlackHolesPull` (4.9 r out) checks the goggles line names the cost the screen shows and the update tag carries it; new `AnchorHoldGameTests.anAnchorWithNothingToHoldAgainstShowsNoHoldCost` (batch `anchor_goggles`, out of every reach): a charged Anchor holding still costs 0 beyond its upkeep, sends 0, and its goggles have no cost line. RESULTS
- **Fault checks (`tools/fault.py`):** FAULTS
- Not seen in a client: CLIENT

## Decisions pending (for the owner)
- None.
