## hold-refused-mech-test: test only: a Mech an addon won't let be held stays on its thrusters on a wall (2026-11-29)
The known-issues sweep (the owner, 2026-11-28), test only, decided alone (row `n1129c-da-hold-refused-mech-test`). Known issue L34 said that where an addon cancels `BodyHoldEvent.Enter`, a Mech resting on such a wall counts as disengaged but is not held, untested in the game.

- **Test.** `HeldPlayerGameTests.aMechAnAddonWontLetBeHeldStaysOnItsThrustersOnAWall`, at (494_000, 230, 18_000) in batch `held_land` (it sets `gravity.holdBodies` as `anEngagedMechLandsOnAWallAndIsHeld` does): the scene of that test, an engaged Mech moved down onto a vessel's wall in its sideways field, with the test listener's `REFUSE_HOLD` tag. Landed, it counts as down from the air (`engagedNext` false); `Holds.decide` does not hold it; and it stays on its thrusters (`ThrusterFlight.isActive`), so it can fly off the wall.
- L34 stays open, saying it is tested; whether it can go is yours.
- Nothing the game does changed.

Faults caught: 2 of 2: `Holds.decide` posting no `BodyHoldEvent.Enter` (the refused Mech was held on the wall); `ThrusterFlight.isActive` counting a body a field would hold on foot as out of zero-G, as `engagedNext` does (the Mech, not held, was off its thrusters: stuck on the wall).

## Decisions pending (for the owner)
- None.
