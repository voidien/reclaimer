## GameTest batches name the ships left marked removed over a tick (marked-ships-check)

2026-12-10, test harness only, built under the owner's standing yes for test helpers that touch no saves, networking or gameplay (the idea was answered Later; it was next in `docs/debug-tools-backlog.md`).

Closes: n1201h-marked-ships-check

## What was built
- `gametest/LeftBehind` looks at the start of every server tick of the GameTest server (`ServerTickEvent.Pre`; `GameTestPack` puts the class on the game bus there only) for each Sable ship still on its level's list while marked removed: after every level's tick, where an autosave falls, and before the next level tick's head takes it off. Each such ship is noted once a batch, at the game tick it was first seen, and after the batch a `VR_LEFT_MARKED_SHIPS after batch B: N listed while marked removed at a tick's start, as an autosave then would meet them: NAME (ID) in LEVEL at game tick T; ...` line names five and counts the rest. This is the throwaway check that found the cause of the 2026-12-01 autosave crash in one run (`ship/ShipSaveGuard`), kept: a lead for a red run near a save, never a failure.
- A test reads the same with `LeftBehind.markedNow(server)` and `LeftBehind.seen()`.
- `tools/gametest.sh` counts the new lines and prints the first three at the end of a run, beside the other `VR_LEFT_*` kinds. `docs/testing.md` (CI) and `docs/debug-commands.md` list it; the idea's line leaves `docs/debug-tools-backlog.md`.

## Tests
- `LeftBehindTest.theMarkedShipsLineNamesEachShipOnceAtTheTickItWasFirstSeen` (unit): no line with none; a ship seen in two ticks is named once at its first; the line's words.
- `ShipSaveGameTests.aVesselLeftMarkedRemovedOverATickIsNamedAfterTheBatch` (Aeronautics suite, batch `left_marked_ships`): a vessel docked by a station's clamp from the test is found marked and listed at once, is in the batch's sightings once at the dock's game tick after the next tick's start, and the line names it; the level's tick then takes it off its list. The dock rig of `aVesselDockedInTheTickOfASaveDoesNotEndTheServer` moved into a shared helper (`docked`), unchanged.
- `tools/gametest.sh aero ShipSaveGameTests`: 2 of 2 passed; the end of the run printed the new line for the test's vessel (`vr_test_166000 ... at game tick 82`).
- Faults (`tools/fault.py`, 4 of 4 caught): the class left off the game bus ("the next tick's look did not note the vessel once, at the dock's game tick 39: []"); the look keeping ships not marked ("the look did not find the docked vessel listed while marked removed"); a ship noted again each tick it is seen and "unnamed" for a named ship (both `LeftBehindTest`'s expected line).
- Harness change, so `tools/restart-batch.sh` ran first: main 24 of 24, aero 6 of 6 passed.

## Decisions pending (for the owner)
- (Decided alone: test tool.) The line's word is `VR_LEFT_MARKED_SHIPS`, so `tools/gametest.sh`'s `VR_LEFT_*` loop reads it with one more entry; a sighting is kept once a ship a batch (its first tick), not once a tick.
- (Decided alone: test tool.) The look runs at `ServerTickEvent.Pre` on the GameTest server only, every tick, warm server included; it reads each level's ship list and nothing else.

Not seen in a client: a GameTest log line, no player text.
