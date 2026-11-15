## The Gravity Generator's box functions are tested through its peripheral (2026-11-15)
- A computer sets a Gravity Generator's shape and box (`getShape`, `setShape`, `getBox`, `setBox`), but the peripheral's GameTest never called them (a known issue from the box shape: "No GameTest drives the wrench itself or the CC functions; the test calls what they call"). `CCPeripheralGameTests.theGravityGeneratorIsAPeripheral` now requires the four, swaps the shape both ways and refuses an unknown one, keeps the box's sides to 1 up to the largest radius, and checks the box pays by its volume (the owner's answers of 2026-11-10), its height included: at full strength 4 x 4 x 4 costs less than 8 x 4 x 8, and that less than 8 x 8 x 8.
- Tests only; no game code.

## Known issues
- This replaces the known issue "No GameTest drives the wrench itself or the CC functions; the test calls what they call": the CC half is tested now, and the wrench no longer swaps the shape (a sneaking wrench picks the block up, as Create's does; `GravityGameTests.aScreenSetsTheGenerator` checks that).
