## 2026-12-21: A surfacing wreck finds room beside a rock (`surfacing-finds-room`)

- A wreck surfacing builds its wreck at its cloud's centre, and only when every block of it lands on air. That spot never moves, and rocks stand in clouds, so with one rock there the cloud thinned and the Relic Scanner heard a wreck for half an hour, and none ever came. Found by reading the code, not seen in a game.
- It now tries other places as well, nearest first and one a second: the spot, then a quarter, a half and three quarters of the radius off along each axis (24, 48 and 72 blocks), all where the cloud thins. The mark and the scanner follow the wreck once it is built, as before. A place whose chunks are not loaded yet is not counted as blocked. How many were blocked is kept with the run (`blocked` in its state; an older save reads 0).
- Tests: GameTest `WreckSurfacingGameTests.aWreckSurfacesBesideTheRockInItsPlace`; unit test `WreckSurfacingsTest.aBlockedWreckHasOtherPlacesNearestFirstAllWhereTheCloudThins`. Faults: `surfacing-finds-room.txt`.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-surfacing-finds-room`.
- Known issues: none.
- Not seen in a client: the wreck looks as it did, only its place can differ.
