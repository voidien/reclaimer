## 2026-12-22: A sneaking held player stops at an edge beside the other frame's blocks (`sneak-edge-both-frames`)
- A player held on a deck beside a rock or a station, or held to world blocks beside a parked ship, walked off an edge while sneaking: the edge stop was off wherever a block that is not its frame's was near. It now stops there as anywhere, and sneaks over onto such a block where it lies flush.
- `FrameSweep.backOff` takes those blocks as well and counts one as floor by its real, turned shape (`BodyBoxes.push`), not its bounds. `Holds.walkSweep` hands it `worldNear`'s, read once, only for a sneaking player on the axis.
- Tests: `FrameSweepTest` (a block beside the lane, a flush floor, a turned block, each for every up), `HeldPlayerGameTests.aSneakingHeldPlayerStopsAtTheDecksEdgeWithAWorldBlockBesideIt` and `aSneakingHeldPlayerWalksOffTheDeckOntoTheWorldsFloor`, `HeldWorldGameTests.aSneakingPlayerHeldToTheWorldStopsAtAnEdgeWithAShipBesideIt`. FAULTS_RESULT
- Not seen in a client: the server walks the test player with the code its client runs.
- Known issues: `ship-meets-walker` keeps only its cost note. A leaning body (off the axis) still has no edge stop (L40).
