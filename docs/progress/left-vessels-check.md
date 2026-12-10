## GameTest batches name the test vessels they leave unloaded and kept (left-vessels-check)

2026-12-10, test harness only, built under the owner's standing yes for test helpers that touch no saves, networking or gameplay (the idea was answered Later; it was next in `docs/debug-tools-backlog.md`).

Closes: n1201c-left-vessels-check

## What was built
- The loaded half was built already: `VR_LEFT_SHIPS` (`gametest/LeftBehind`) names every ship a batch leaves loaded, test vessels included. This adds the half left: test vessels (ships named `vr_test_*`) a batch leaves unloaded and kept by Sable, which loads one again in whatever later batch loads its chunk. Sable lists no unloaded ship, so `LeftBehind.watchVessels` (a Sable observer on every server level, the GameTest server only, started by `GameTestPack`) notes a test vessel as Sable unloads it and forgets it as it loads again or is removed for good. After each batch a `VR_LEFT_SAVED_VESSELS after batch B: N new test vessels unloaded and kept, to load again with their chunk (M in all): NAME (ID) in LEVEL at X Y Z, unloaded in game tick T; ...` line names five and counts the rest, counting only what the batch added, as the other kinds do.
- `tools/gametest.sh` counts the new lines and prints the first three at the end of a run; `docs/testing.md` and `docs/debug-commands.md` list it; the idea's two lines leave `docs/debug-tools-backlog.md`.

## Tests
- `LeftBehindTest.theSavedVesselsLineNamesEachTestVesselKeptUnloaded` (unit): no line with none; only `vr_test_` names are test vessels; the line's words.
- `LeftBehindGameTests.aTestVesselUnloadedWithItsChunkGetsTheSavedVesselsLine` (main suite): a test vessel and a ship of another name are made in a chunk the test holds, which it then lets go; once Sable has unloaded both with it, the line names the test vessel alone; the chunk is held again, Sable loads both back, the watch no longer lists the vessel, nor after the test removes it. (Calling Sable's `removeSubLevel(ship, UNLOADED)` or its holding map's `moveToUnloaded` straight from the test did not keep a ship Sable would load again, so the test goes through a real chunk unload.) `tools/gametest.sh main LeftBehindGameTests`: 2 of 2 passed.
- Faults (`tools/fault.py`, 5 of 5 caught): the watch never started ("no saved vessels line names the unloaded test vessel alone"); every removal noted, not only an unload ("the watch lists the vessel removed for good"); a load not forgetting ("the watch still lists the vessel Sable loaded again"); every named ship taken for a test vessel ("... 2 new test vessels"); the line's place in the wrong order (`LeftBehindTest`'s expected line).
- Harness change, so `tools/restart-batch.sh` ran first: main 24 of 24, aero 6 of 6 passed.
- Known: the line also names a vessel a test unloads by calling `removeSubLevel(ship, UNLOADED)` itself (`RelayGameTests`, `HudPinsGameTests` and a few more do), which Sable may not load again; that is still a leftover of that test worth seeing.

## Decisions pending (for the owner)
- (Decided alone: test tool.) A line of its own, `VR_LEFT_SAVED_VESSELS`, for the unloaded ones; the loaded ones stay on `VR_LEFT_SHIPS`, so a test vessel is never named twice.
- (Decided alone: test tool.) "Saved" is read as unloaded and kept by Sable (its removal reason `UNLOADED`), noted as it happens; the save files on disk are not read, since Sable gives no public list of them.

Not seen in a client: a GameTest log line, no player text.
