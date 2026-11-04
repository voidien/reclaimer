## First Structure: a first base
- The owner's answer: "Build a first base: a Backup Core on a platform", and the Backup Core opens earlier. First Structure is now an `all_of`: a Backup Core made (`items_made`) and 10 blocks placed for its platform (`blocks_placed`), both criteria that already existed, so it is data only. The Backup Core's recipe moves from Diversified to First Dust. The core costs all four dusts, so First Structure comes once they are gathered, later than before, as the answer said. Tether Anchor and Brass Trim still open with it.
- Tests: `NaniteGameTests.aBackupCoreOnTenBlocksReachesFirstStructure` (ten blocks alone are not a base) and `ReplicatorLogicTest.milestonesAndUnlockDiff`.

## Decisions pending (for the owner)
- **First Structure's platform:** read as "a Backup Core made, and 10 blocks placed", not a check that the core sits on the blocks. A real "core on a platform" check would need a new criterion and the core's position; say if it should.
