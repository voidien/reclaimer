## Restart tests: a flushing save is not a bare one (`restart-bare-flush`, tests only)
- Known issue `bare-saves-in-restart-tests` closed, and its file deleted: all 19 first halves it listed save with `level.save(null, true, false)`, and none has the race it named. NeoForge's `ServerLevel.save` ends, when `flush` is set, in `IOUtilities.waitUntilIOWorkerComplete()`, the same worker `SavedData.save` hands its write to (`IOUtilities.withIOWorker`), after `saveLevelData()` and the chunk and entity writes that flush waits for (read in the NeoForge 21.1.265 sources). `RestartListedTest`'s reader matched any `.save(null,` and so listed them as bare.
- `RestartListedTest.BARE_SAVE` now matches `getDataStorage().save()` and `.save(null, false` only, the two forms the owner's rule names (n1209n-idea-bare-save-check). The grandfather list `SAVED_BARE_BEFORE` is gone, since nothing is left on it: any first half that saves bare now fails the check by name.
- `theBareSaveReaderFindsOneOnTheWay` gained a case: a first half with `space.save(null, true, false)` is not bare.
- No GameTest changed, so no restart pair was run: the 19 tests are as they were.
- Tests: `RestartListedTest` (fastTest). Faults (`tools/fault.py`, 3): the old broad pattern (the 19 come back as bare); a reader blind to `flush=false` (the reader's own `level.save(null, false, false)` case); and `aFlownDroneOutlivesACrash`'s first half switched to `space.save(null, false, false)` (the check names it).
- Known issues: none new. Deleted: `docs/known-issues/bare-saves-in-restart-tests.md` (`bare-save-check`, 2026-12-10).

## Decisions pending (for the owner)
- (n1219b-da-restart-bare-flush) Closed the bare-save known issue by narrowing the reader, not by moving 19 tests to `RestartTests.saveLevelData`: they already wait (a flushing save joins NeoForge's IO worker), and moving them would add a disk check they don't need. Decided alone (tests).
