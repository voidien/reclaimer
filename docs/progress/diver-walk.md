## 2026-12-22: The Diver walks slowly, a heavy waddle (body overhaul: `diver-walk`)
- The Diver walks and runs at 0.7 of a player's speed, about 3.0 and 3.9 blocks a second (the owner's answer of 2026-12-22 to `n1222y-q-diver-walk-speed`). It is the size class's `walk_pace`, data that was there for the Colossus, so nothing asks whether a body is a Diver; `SizeClass.pacing` sets it alone, without a step height. Its flight is as it was.
- The walk and the run are made again for that speed, in both looks: a stride takes 0.42 s walking and 0.36 s running (was 0.32 s for both), each boot is on the ground for longer, and the barrel rolls and sways more. The boots are placed from the speed (`PACE` in `tools/art/models/specs/entity/_diver_moves.js`), so they stay where they stand.
- `docs/design/extension-points.md` says what `walk_pace` is for the Diver and that a rig's gaits are made for one speed.
- Tests: `SizeClassWalkTest` (`aPaceAloneKeepsTheStep`, `theColossusStridesTheDiverWaddlesAndTheOthersWalkAsAPlayer`), `DiverRigTest.aBootOnTheGroundDoesNotSlide` at the size class's own pace, `BodyPresetGameTests.aDiverWalksAtSevenTenthsOfAPlayersPace`; and `aDiverHasTheOwnersNumbers` reads the suit's own inventory row, which the most a body opens (three) hid. `BodyPresetGameTests`, `MagBootsGameTests` and `HelmWalkGameTests` pass (27 tests), the art kit's model tests pass, and `runData` changes nothing.
- Seen to fail: 3 unit faults, and in the GameTests the pace and a suit with a second inventory row (all caught).
- Client look: on Earth, a walk seen from behind; it waddles, and `debug walk` says pace 0.70 and a walking speed of 0.07 (0.1 without). The run met a wall, so the run's gait was seen only in the kit's pictures.
- Known issues: none new.
- Left: nothing.
