## Tests: the slow Mag Clamp pull takes its two ships away (2026-11-30)
- **What changed:** `MagClampGameTests.aSlowPullIsNotAStall` (batch `mag_clamp_slow`) built its two ships at `AREA.offset(200, 0, 0)`, x 3600, and never removed them. Its after-batch step called `afterMagClamp`, whose sweep removes the ships within 200 blocks of `AREA` along x (strictly less than 200), so the clamp's ship at x 3601 and the other at x 3605 were just outside it and stayed loaded for the rest of the run. The game is not at fault: the test simply never asked for them to go. The test now removes every ship within 24 blocks of its spot (`SLOW_SPOT`) when it ends, in the same `finally` that puts the config back, and then checks that none is still loaded there. The batch's `afterSlowClamp` removes them too, so a failed test leaves nothing either.
- **Tests:** test only.
  - Before, run alone on `main` (`tools/gametest.sh main aSlowPullIsNotAStall`): passed, with `VR_LEFT_SHIPS after batch mag_clamp_slow:0: 2 new still loaded (2 in all): unnamed (76cdf74f) in void_reclaimer:deep_space at 3601 231 3501; unnamed (a6569483) in void_reclaimer:deep_space at 3605 231 3501`.
  - After, run alone: passed, and no `VR_LEFT_*` line in `build/gametest-main.log`.
  - `tools/fault.py` with the test's own removal taken out: caught, the test fails on "the slow pull left 2 ship(s) loaded at its spot". That run's log has no `VR_LEFT_*` line either, so the after-batch step takes the ships of a failed test.

## Decisions pending (for the owner)
- None.
