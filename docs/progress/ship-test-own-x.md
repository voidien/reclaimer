## GameTests: each ship test names its ship at its own X (2026-12-05, ship-test-own-x)
- **What changed:** `AeronauticsGameTests.nameShip` names a test's ship `vr_test_<X>` by its X alone and refuses a second live ship of that name. Three pairs of ship-naming tests shared an X (GameTestSpotsTest passes them: their areas are 1,000 or more blocks apart in Z), so whichever ran second failed when the first's ship was still live: `aShipSableStillCountsABodyAsOnIsItsFrameOnlyWithinRange` and `theDampenerStopsABodyAtTheSpeedOfTheShipItLeft` (X 96_400; seen in control-rows-state's verify on 2026-12-05: "another ship is already named vr_test_96400"), `theSpeedCheckGoesByTheShipABodyFliesWith` and `aShipKeepsItsContentsWhenItsPlotWasLookedAtFirst` (96_000), `aTetherAnchorAboardAShipRecallsToTheShip` and `ShipPortalGameTests.aCoreThatCrossesThePortalIsWrittenDownForAnOwnerWhoWasAway` (114_000). One of each pair moves to a free X: the dampener test to 96_200, the speed check to 96_300, the tether anchor to 114_500. No other coordinate in the three tests is fixed.
- **Tests:** the three tests, moved; found by scanning every GameTest that calls `nameShip` or `helmShip` for its first `BlockPos` X (95 Xs, these three shared).
- **Seen to fail:** the clash itself, in control-rows-state's aero run (order-dependent, so not forced here); no new assertion, so no fault.
- Not seen in a client: test positions only.
- Left: nothing checks that two ship-naming tests have their own X; an idea row (n1205f-idea-ship-name-x-check) proposes a fastTest check.
- Old wording: none.

## Decisions pending (for the owner)
- None.
