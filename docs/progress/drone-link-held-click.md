## 2026-12-21: One press links one block on a Helper Drone (`drone-link-held-click`)
- The use key held down uses a block again every 4 ticks (0.2 s). Sneak-using a chest with a Helper Drone a moment too long made it the source and then the destination too, and holding it on the destination started the job over with that block as the source. Uses of one block within 8 ticks of each other, with the links as the last one left them, are now one press.
- A new press on the source keeps it the source alone, so a drone is never linked from a block to itself. A new press on a block of a finished pair starts over with it, as before.
- Taking a drone back puts its item in the empty hand that took it, so the same press, held, then used the item in the air: a ferry became a collector where the player stood. Until that press ends it links nothing.
- Not seen in a client: no words changed; the lines are the ones there were.
- Test: `HelperDroneGameTests.aHeldPressLinksABlockOnceAndNeverToItself`, `aPressHeldAfterTakingADroneBackKeepsItsLinks`.
- The Watch drone's test (`CCDroneJobGameTests.aWatchDroneIsLinkedToAPadAndWatchesThere`) used one pad twice in one tick, which now reads as one press: its second use is another player's.
