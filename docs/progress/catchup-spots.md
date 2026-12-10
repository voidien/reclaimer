## Tests: a spot check for the catch-up GameTests (catchup-spots)

2026-12-10, a test helper under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`). Read first: the fix of 2026-11-30 (catchup-test-spot-clear, `PROGRESS.md` "the catch-up GameTest of a player riding a deck moves to a spot clear of the others' landings").

Closes: n1130y-catchup-spots

## What was built
- `gametest/blackholes/CatchUpSpots`: each test of `BlackHoleCatchUpGameTests` writes down, per batch, where its flight starts (`withCircle`) and where its catch-up is planned to land (`wake`, which every wake of the class now goes through before `ShipCatchUp.wokeAfter`). The second test of a batch to write a spot too near another test's fails at once, naming both spots, whatever order they run in. Spots are forgotten as each batch ends and as a warm run begins.
- Two distances: any two spots of two tests stay 32 blocks apart along each axis (`NEAR`: no deck built or landing on or by another); a landing whose test times its wait (`aDeckOnACircleCatchesUpAlongIt` and the capped one through `caughtUp`, `aGuestStaysArmedWhileTheirVesselWaitsToCatchUp`) stays 64 blocks from every other test's spot along x and z, at any height (`FAR`: four chunks; the clash of 2026-11-30 was 46). A plain four-chunk rule for every spot was tried first and flagged 11 pairs: the batch's thirty-odd spots round one small black hole cannot all be that far apart, and a landing that loads early matters only to a test that times its wait.
- The planned landing is walked as `ShipCatchUp` walks it (`OrbitPath.walk` with the cap on the ticks, the level's height and `ShipCatchUp.otherReaches`), from the deck's middle and speed at the wake, without the hull's inset (a block or two). A resume cancelled from the start and a path that ends in the black hole (`Fate.LOST`) land nowhere and write no landing.
- It found one real near clash: `aDeckSlungTowardAnotherBlackHoleStopsAtItsReach` was built 11 blocks from `aDeckOnACircleCatchesUpAlongIt`'s deck (both seven edge radii out, the next hole lying nearly along +x); it now sets out nine edge radii out (its speeds are worked out from that radius). All 18 tests of the class pass.
- No main-code change: everything is in the GameTest class and its helper. Not a GameTest-harness change (no mixin, `TestAreas` or root harness class), so the restart batches were not run.

## Tests
- `CatchUpSpotsTest` (unit): two spots within 32 clash and name both, 33 along any axis or a deck high above do not; a landing that must wait clashes within 64 along x and z at any height, whichever was written first, and a plain landing that near does not; a test's own spots, another batch's and a cleared batch never clash.
- Faults (`tools/fault.py`): unit, 3 of 3 caught (the waiting rule off, a test's own spots counted, height ignored); GameTest, 3 of 3 caught, each failing on the clash it names (the slung deck back at seven radii: the circle deck's start within 32 of it; the player test back on its spot of before 2026-11-30: the circle deck's waiting landing within 64 of it; a lost path's landing written down).

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): two distances, 32 blocks for any two spots and 64 along x and z for a landing whose test times its wait, rather than one four-chunk rule for every spot (which would have meant moving most of the batch).
- Decided alone (tools, tests and debug aids): the planned landing is predicted in the test from the same public path walk rather than read from `ShipCatchUp`, which keeps it private (no main-code change); it leaves out the hull's inset.
- Decided alone (tools, tests and debug aids): `aDeckSlungTowardAnotherBlackHoleStopsAtItsReach` sets out at nine edge radii, not seven, to clear the circle deck.

Not seen in a client: no player text.
