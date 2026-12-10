## Tests: no restart first half saves the level's data without waiting (2026-12-10, `bare-save-check`)
- The owner's "Build it" on `n1209n-idea-bare-save-check`: `RestartListedTest.noFirstHalfSavesTheLevelsDataWithoutWaiting` fails a restart test whose first half (or a method of the same file it calls) saves with a bare `getDataStorage().save()` or `level.save(null, false, false)`, whose writes a crash right after can lose; `RestartTests.saveLevelData(level)` waits for the disk. A source check, no runtime cost. 19 first halves on main already saved bare: they are listed in `SAVED_BARE_BEFORE` and a known issue (`docs/known-issues/bare-saves-in-restart-tests.md`), and a listed name that no longer saves bare fails too, so the list only shrinks.
- The reader is the crash reader's walk made general (`reaches(source, name, pattern)`); `theBareSaveReaderFindsOneOnTheWay` pins it on a small source (in the method, one call down, `saveLevelData` passes, an entity's `save` is not the level's).
- Fault check (`tools/fault.py "unit *RestartListedTest"`): the reader made to find nothing was caught.
- Closes: n1209n-idea-bare-save-check
- Not seen in a client: a unit test only.

## Decisions pending (for the owner)
- (Decided alone: tests.) Only a first half's own file is followed, as the crash check does: a bare save inside a shared helper of another file is not seen.
- (Decided alone: tests.) The 19 first halves that already saved bare are listed, not rewritten in this PR: `level.save(null, false, false)` also saves chunks, so each move to `saveLevelData` needs its own restart run (the known issue).
