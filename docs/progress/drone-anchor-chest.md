## A test for Helper Drones at the Station Anchor's chest (2026-11-15)
- Helper Drones reach the Anchor's chest through its item capability, as a hopper does, but no test had a drone use it (a known issue from the Anchor's chest, A2). `HelperDroneGameTests.aDroneFerriesIntoAndOutOfAStationAnchorsChest` (main suite, X 90_300): one drone ferries 20 stones from a chest into an Anchor in the world, then a second ferries them out to another chest, leaving the Anchor empty.
- Tests only; no game code.
- Docs: `docs/design/ships-and-stations.md` (the Anchor's chest).

## Known issues
- This replaces the known issue "Helper Drones were not tested against the chest; they reach it through the same item capability as a hopper."
