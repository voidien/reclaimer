## A discovery's rock that is mined away leaves no saved row (rocks-gone-for-good, 2026-12-21)
- A comet's head or a shower's rock removed for good during its run (mined away, or by a command) was taken for one Sable had put away with its chunk, so the run's end saved a row that nothing could ever finish. Now Sable's own word that a ship is gone for good (`RockBodies.init`) is kept in the level's discovery clock for the session, and the run's end keeps no row for such a rock.
- Not covered: a world closed between the rock's end and its run's end still keeps one row, which does nothing (at most 1024 are kept). Rows saved before this stay until newer ones push them out.
- The known issue `rock-orphans-saved` is closed.
- GameTest: `RockOrphanGameTests.aHeadMinedAwayDuringItsRunLeavesNoRow`. Fault: the clock forgets what Sable removed; caught (1 of 1).
- Not seen in a client: only a saved row changes.
