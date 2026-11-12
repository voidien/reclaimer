## Station Anchor: two Anchors share one upkeep (2026-11-12)
The owner's answer to `n1112a-anchor-two`: "Share one upkeep between them".
- `AnchorRules.share(upkeep, holders, index, tick)`: each holding Anchor's part of the station's upkeep this tick. The parts add up to the upkeep exactly; what does not divide (10 FE over 3) goes one unit each to as many Anchors, a different one first each tick, so over as many ticks as Anchors each has paid the same. No state is kept.
- `StationAnchorBlockEntity.stationUpkeep()` is the whole upkeep (what `energyPerTick()` was); `energyPerTick()` is now the Anchor's own part, rounded up (`AnchorRules.shareShown`), so the screen's "N FE/t" and time left, the low-reserve warning and CC `getEnergyUse()` show the part. `AnchorHold.holders` counts the holding Anchors aboard and the place of one.
- A stop (a hit) is still paid by the first Anchor, then the next: not asked, not changed.
- Tests: `AnchorRulesTest.anchorsHoldingOneStationShareItsUpkeepToTheUnit`; `AnchorHoldGameTests.twoAnchorsShareOneUpkeep` at (6_400, 230, 0): two charged Anchors on one deck lose 300 FE together over 30 ticks, 150 each, and each says 5 FE/t.
- Fault check (each paying the whole upkeep): caught, with "spent 300 and 300 FE, the station's upkeep 10 FE/t".
- Also: the javadoc of `anAnchorGivesWayToAHitItsReserveCannotPay`, which the last PR's new test had been set under, is back on its test.

## Known issues: shared upkeep (2026-11-12)
- An Anchor that runs empty stops sharing at its next tick; for that one tick the others do not cover its part.
- Each Anchor counts the station's blocks on its own ten-second clock, so for up to ten seconds after the station grows past its limit two Anchors can split two slightly different upkeeps.
- Two Anchors sharing were not seen in a client.
