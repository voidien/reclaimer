## bh5-cc-anchor-hold: a computer reads a Station Anchor's cost of holding and its time left (2026-11-29)
Black holes Phase 5, the CC half of step 5 (`docs/design/plans.md`, "Phase 5 plan"; the T14's CC lane, on the Omen's `bh5-anchor-time-left`, 47c107413).

- **`StationAnchorPeripheral.getHoldCost()`**: Forge Energy a tick holding its station has cost beyond `getEnergyUse()` over the last second, the stops its Anchors paid for (a hit, a black hole's pull, a steady push), exact with its fraction (`StationAnchorBlockEntity.holdCostPerTick()`; the screen and goggles round it up); 0 while nothing pushes it or it holds no station.
- **`StationAnchorPeripheral.getTimeLeft()`**: whole seconds its reserve lasts at its upkeep and that cost, as its low-reserve warning counts them (`secondsLeft()`); -1 while nothing drains it.
- `docs/CC_PERIPHERALS.md`'s Station Anchor table names both.
- **Test.** `AnchorBlackHoleGameTests.aComputerReadsAnAnchorsHoldCostAndTimeLeftInAPull` (batch `anchor_black_hole_cc`): a charged Anchor holding a deck 5 edge radii from the black hole nearest spawn, a second after it caught it, reads through the peripheral the Anchor's own numbers, a cost above nought and a time left under 0.8 of what the upkeep alone gives. At the test's moment the Anchor read 12.7 FE a tick of stops. Faults: the cost read as nought, and the time left counted on the upkeep alone (445 s where the pull gives 196): 2 of 2 caught.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
