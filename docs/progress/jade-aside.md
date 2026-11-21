## jade-aside: Jade's box slides beside the pinned objective instead of under it (2026-11-21)
Found in the survival run's client pass (`docs/progress/survival-run-check.md`): at 1280 x 720 (GUI 427 wide), Jade's box for a block with long lines (the Steam Turbine's, 200 px) reached the pinned objective at the top left, so it moved under it, to the middle of the screen: over the crosshair, and over Create's goggles box, which shows the same lines. It now slides sideways first, right of the corner pieces on the left half or left of those on the right, where it fits on the screen and touches no other piece (`KeepOut.aside`, pure), and moves down only where it does not (`JadeClearance`). Tests: `KeepOutTest.aWideBoxAtTheTopSlidesRightOfTheObjectiveWhereItFits`, `aBoxThatWouldNotFitBesideStaysForBelowToMove`, `aBoxTouchingTheRightCornerSlidesLeft`. Fault caught (1 of 1): `aside` giving back the box's own x fails the two tests that slide it ("expected: <106> but was: <80>", "expected: <165> but was: <250>").
- Client look: (2026-11-21, 1280 x 720 at GUI scale 3, goggles on) a Steam Turbine's box and a Solar Panel's stand at the top right of the pinned objective, clear of the crosshair and of the goggles' box.

## Decisions pending

## Ideas for the owner
