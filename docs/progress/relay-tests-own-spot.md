## 2026-12-22: Tests, two railgun tests and two Runner tests no longer share a spot (`relay-tests-own-spot`)
- `RailgunRelayGameTests.aCrateComingUpFromEarthWhenItsRelayFailsDriftsInDeepSpace` failed once in a filtered run with "the Catcher caught a crate whose relay failed". Its Catcher was gone: `CCRailgunRelayGameTests` builds a railgun on the same block of deep space and clears it when it ends. That test has a spot of its own now.
- `RunnerGameTests` had the same fault unseen: two of its tests built their storage at one block. One moved.
- New check in `fastTest`, `GameTestSameBlockTest`: no two tests of one suite and one batch write the same far block. `GameTestSpotsTest` works out cleared cubes and leaves out a test that forces its own chunks or goes through a rig's helper, which is how both pairs got by. Five blocks that two tests name without harm are listed in it with the reason.
- Seen to fail: 4 unit faults, each caught by its own test.
- No player sees any of it.
- Known issues: none.

## Decisions pending (for the owner)
- (n1222z-da-same-block-check) The check above. Decided alone: it is a test.
