## Drifting asteroids PR 3: a watch drone warns of drifting rocks coming for its pad (2026-11-19)

Build order step 8, the last of the three drift PRs. The Drifting Asteroids Calls page (row `n1119g-drift-warn`, answered as recommended on 2026-11-19) asked that the watch drone warn of drifting rocks on course too.

- `helper/WatchWarnings.driftingOnCourse` counts the level's loaded drifting rocks (`DriftingRocks.drifting`, so it loads nothing) that are on course for the pad (`WatchSight.driftOnCourse`). A rock counts when both hold:
  - it is coming nearer at 0.05 blocks a second or more;
  - its straight path within the Storm Scanner's lead (`StormScanner.LEAD_SECONDS`, 300 s) passes within `helper.watchRange` (64) of the pad. So it is warned of as early as the drone warns of weather.
- These rocks are added to the debris rocks on course. The warning, the `vr_watch` event's count, the redstone signal (15) and `WatchDroneWarningEvent` (`ROCKS`) carry them together.
- How a drifting rock differs from a debris rock: a drifting rock already within reach counts only while it comes nearer. A debris rock lives for seconds, so one within reach always counts; a drifting rock drifts on for good, so a still one, or one going away, is no news.
- The warning line now reads "N rocks on course", not "N debris rocks"; the `watchRange` config comment says the same.
- The HUD rock marks (`helper/WatchMarks`) still mark only debris rocks. A drifting rock is a ship the player can already see.
- Tests:
  - Unit test `WatchSightTest.aDriftingRockIsOnCourseOnlyWhileItComesNearerWithinTheLead`: a rock 200 blocks out at half a block a second is on course within 500 s but not within 200 s; one passing 50 blocks to the side is on course within 64 but not within 32; within reach, a coming rock counts but a rock going away, a still one and one slower than a drift do not, though a debris rock going away would.
  - GameTest `CCDroneJobGameTests.aWatchDroneTellsOfADriftingRockComingButNotOfOneGoingAwayOrStill`: with a watch drone at its pad, a rock drifting away and a still rock, both 12 blocks off, are not told in 2 s; a third rock coming over the pad is told once, as one rock. It reads only `rocks` events, since a test beside it may change the level's weather.
- Docs:
  - `docs/CC_PERIPHERALS.md` (`setWatch`, `vr_watch`);
  - `docs/design/extension-points.md` (the `WatchDroneWarningEvent` row);
  - `docs/design/machines-and-materials.md` ("Drifting rocks").

Seen to fail (`tools/fault.py`, 3 of 3 caught):
- the drifting rocks left out of the count (`+ driftingOnCourse(level, place, range)` taken out): the GameTest fails with "a drifting rock coming over the pad was told 0 times, last null";
- a rock within reach counted whether it comes nearer or not: the unit test fails with "a rock going away was on course";
- a rock counted however slowly it drifts: the unit test fails with "a rock slower than a drift was on course".

Not seen in a client: the warning is a chat line and a `vr_watch` event, read by the GameTest; the HUD rock marks, the one part a player sees, are as they were.
