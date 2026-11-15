## A leaning body let go is lifted clear along its box's up (2026-11-15, tests only)
- Closes half of the known issue of "Held bodies 3.2d, part 1" (2026-11-09): "`liftClear` off the axis has no test of its own." The other half, a wall check where the turned square and the axis square answer differently, stays.
- `HeldRuleGameTests.aPigDroppedBesideABallRestsOnItsSide` now also lets the leaning pig go. Its world-upright box would stand partly in the ball's side, so `Holds.release` lifts it clear first: the test reads its place before and after, and the lift must be over 0.1 and along the up its box stands along (`Holds.boxUp`, turned with the deck), within a thousandth of a radian. It was lifted 0.32, 0.24 rad off east and along its box's up to the last bit; the test logs it ("Point ball: let go"). The iron block the test puts on its eyes is taken away first, so the lift meets only the ball.
- **Seen to fail** (`tools/fault.py`): `liftClear` lifting along the face's axis (`hold.up`) in place of the box's up: "a leaning pig let go off a ball's side was not lifted clear along its box's up: let go, it was lifted 0.3000, 0.23978 rad off it".
- No game code changed.

## Known issues that later tests already cover (2026-11-15)
A read of the "Not tested" lines in `PROGRESS.md` against the tests found five that a test covers, with no note saying so:
- "The goggles' "Colour:" line has no test" (ship lights take a dye): `HullGameTests.aDyeColoursAShipLight` reads it for red, blue, lime and yellow, and none for white. The color handler is client-only and still has none.
- "no test yet fails for a new screen with no opener" (the debug screens, part 2): `DebugScreensTest.everyScreenHasAnOpenerOrAReasonItHasNone` does, unless the screen is given a reason in its `NO_OPENER`.
- "a docked ship under a script has no GameTest yet" (CC item 2, PR B): `AeronauticsGameTests.aDockedVesselIsNotTheScripts` ("Test: a docked vessel is not the script's", 2026-11-15).
- "The left-alone cases for a body's mirror, a carried entity, a player's mount and an entity in a ship's plot have no GameTest of their own" (black holes, the edge takes loose things): `BlackHoleLooseGameTests.whatTheEdgeLeavesAloneIsNotTaken` covers the mount, the mirror and the carried item. The fourth, one in a ship's plot, stays untested: a plot lies where Sable puts it, never by a black hole a test can choose.
- "The held-frame, carried, creative and flight-tracker guards have no test of their own" (a body takes no melee, drowning or suffocation): `BodyHarmGameTests.aHeldBodyIsNotMovedOut`, `aCarriedBodyIsNotMovedOut`, `aCreativeBodyIsNotMovedOut` and `aBodyMovedOutStartsItsFlightRecordAgain`.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
