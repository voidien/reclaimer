## Fix: a Helm has its top as soon as it is placed (red main after Phase 2.1)
- **Red main:** CI on e085ddd9 failed `showcase_blocks_machines`: "built again is not the same", 833 blocks then 834, the difference being `void_reclaimer:helm_top` over the gallery's Helm. This is the flake seen once before. It never came from Phase 2.1.
- **Cause:** a Helm grew its top only in its block entity's tick, once every 20 game ticks. So whether a freshly built Helm had its top when the showcase counted its blocks was a matter of timing.
- **Fix:** `HelmBlock.onPlace` grows the top when the chair is placed, by any means (a player, a command, the showcase). The tick still grows one for a chair from an old save, or for one whose roof was taken away.
- **Also:** `StationGameTests.theShipOverlayReadsAShipsBoxAndMassFromSable` now counts 48 blocks, not 47. The station scene's Helm has its top when the ship is assembled, which before came only if the tick happened to grow it first.
- **Test:** `HelmChairGameTests.aPlacedChairHasItsTopAtOnce`. Fault checked: without the place-time growth it reads "the chair had no top right after it was placed".
