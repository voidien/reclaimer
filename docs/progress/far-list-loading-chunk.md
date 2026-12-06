## Far screens: the far list reads only a chunk that is fully loaded (2026-12-06, far-list-loading-chunk)
- A bug fix from the review of control-rename-payload. `link/FarScreenPlaces` asked `level.isLoaded` before reading a row's block, in `checked` (every far open of a place, and `control/ControlReach`'s listed gate on every write from afar, walk the whole list), in `note` and in a multi-place's snapshots. `isLoaded` also counts a chunk whose ticket is up but which is still loading, and the block read after it then holds the server thread until the chunk is done: a far list row whose chunk was loading (the player flying toward it) could stall the server on a write or a far open. `control/CLAUDE.md` already forbids `isLoaded` for writes.
- Now all three ask `FarScreenPlaces.loadedNow`, `getChunkNow` (never loads or waits), as `ControlReach`'s chunk gate and `GridCensus` do; a row whose chunk is still loading is kept as it is, as an unloaded one is.
- **Tests:** no new test: a chunk caught mid-load cannot be made on demand in a GameTest without a race, so a test of it would be flaky. The far list's and the far open's tests ran green on the change (`FarScreens*`, `FarScreenList*` in main; `ControlReach*`, `FarOpenGrid*` in aero). Not fault-checked, for the same reason.
- Not seen in a client: nothing a player sees changes.

## Decisions pending (for the owner)
- None.
