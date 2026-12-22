## 2026-12-21: A Spire says where its frame has a gap, or what is in its way (`spire-frame-gap`)

Found by reading the code in the known-issues sweep.

- A Spire tower's frame is 47 blocks. One missing gave only what the frame is, and a block inside it only "Something is inside the tower's frame."
- It now says "The frame is incomplete: one frame block is missing, at 12 70 -34.", or how many and the one nearest the player, as the launch ring does; and "Something is inside the tower's frame: Stone, at 12 71 -30.", the block nearest the player. With more than half of the frame missing the line says what the frame is, as before.
- What assembles, and the CC `assemble()` answers, are as before.
- Tests: `SpireTowerGameTests.aGapOrAnObstacleRefusesAssembly` reads each line.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-spire-frame-gap`.

Not seen in a client: the test reads each line; they show on the action bar, where the shorter lines already did.
