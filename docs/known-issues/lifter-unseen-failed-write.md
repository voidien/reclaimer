area: Body (`body/`, rendering, G-force, wear)
checked: 2026-12-22
reachable: unchecked

A Lifter's move counts a chunk or a vessel as written once the write was handed over and waited for (`link/WorldWrites`). A disk that then refuses it (full, or taken away) only logs an error, and nothing tells the Lifter. The player's file is written next, so after a crash a block just set down may be in neither place, or one just lifted in both. It takes a failing disk and a crash before the next save. The Runner's hand-over counts a chunk's write the same way. Found by a review reading the code, not reproduced. (`lifter-pack`, 2026-12-22)
