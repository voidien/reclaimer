## Tests: game-save-waits, a check that game code saves a level's data only through the helper that waits for the disk (2026-12-18, game-save-waits)

From the debug-tools backlog (`t1128a-saves-util`, the owner's Later of 2026-12-01; the standing yes for test helpers): the railgun shot review found twice that `getDataStorage().save()` only queues the write.
- `GameSaveWaitsTest` walks `src/main/java/com/voidreclaimer` outside `gametest/` and fails on a bare save of a level's data, `getDataStorage().save()` or `level.save(null, ...)` (the same two forms `RestartListedTest` looks for in the restart halves), anywhere but `Links.saveLevelDataNow`, whose next line waits for NeoForge's saving thread; a second test holds the helper to that wait. Comment lines are left out, since the link and railgun `CLAUDE.md`-style warnings name the bare call. Today game code has no bare save but the helper's own.
- Built: the check. Not built: moving `Links.saveLevelDataNow` to a neutral util class. It has 16 callers in 9 files, saved-data paths every one (railgun, probe, black hole, seats, dust), so the move is churn across them for a name; the check is what stops the finding recurring. The backlog line is gone; the move can come back as its own idea.
- Faults caught: 3 of 3 (`tools/light.sh tools/fault.py`): a probe flight's save made bare (`getDataStorage().save()`), the helper's wait taken out (both tests fail), and a seat-away save made `save(null, false, false)`.
- Not seen in a client: test only.
- Old wording: none.
- Left: nothing.

## Decisions pending (for the owner)
- (n1218h-da-gsave-nomove) Built the check of `t1128a-saves-util` and not its move of `Links.saveLevelDataNow` to a neutral util: 16 callers in 9 saved-data files for a rename, while the check alone keeps the finding from coming back. Test implementation, decided alone.
