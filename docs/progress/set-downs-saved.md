## 2026-12-24: a pin aboard a ship set down while its player was away outlives a server's restart (`set-downs-saved`)
- **Was** (known issue `block-identity-3`, deleted): where the blocks of a set-down ship went was kept only until the server stopped, so one who was off the server while a friend flew the ship 16 blocks or more, set it down, and the server restarted, lost their HUD pins and far-screen rows aboard it.
- **Now** the moves are saved with the level, in a file of their own (`void_reclaimer_set_downs`, `control/SetDownMoves`): the newest 4096 blocks something refers to. A world without the file has none, an older build ignores it, and a row that can't be read is left out.
- Tests: `SetDownsTest.theMovesOutliveASave`, the restart test `aSetDownBlocksPlaceOutlivesARestart` (in CI's list and the batch). Faults (`tools/fault.py`): 2 of 2 caught.
Not seen in a client: what a pin does with a move is as before (`PinSetDownGameTests`); only how long the move is kept has changed.
