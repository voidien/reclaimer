## cog-beside-belt-test: test only: a flying body's Shift-click sets a Create cogwheel on a belt's top and against its side (2026-11-27)

Replay finding 77 (`vrfirst6`, building the belt-fed graphite line) was not a fault of ours. A Shift-click with a Cogwheel in hand set nothing against a belt's north face, where a rock was set: the cell stood right under the crusher rig's Large Cogwheel, and Create refuses a small cog beside a large one of the same axis. Seen in a copy of the save: at the cell under the Large Cogwheel nothing is set (on a branch with a fix that turned out unneeded), and one cell east the same click sets the cog, on that branch and on main. The rule is read from Create's placement code (`CogWheelBlock.isValidCogwheelPosition`); the Large Cogwheel's axis was not read in the save. Create gives no word when it refuses.

- Test only: `HandFeedingGameTests.aFlyingBodyHoldingThrustDownSetsABlockAgainstABelt` now also clicks a belt's top and its north face with two Cogwheels: one is set each time, one is left, and the belt carries nothing but the nuggets. No game code changed.
- The fix first written for it (the item's use run with the sneak set, in `FlightSneakUse`) was dropped: with it switched off the test still passed, and in the client the cog is set without it.

Faults caught: 1 of 1 (hand feeding made to take a cogwheel as a plain item again: "a click with 2 cogwheels on a belt's top: cogwheel set false, 0 left in the hand").

Client look: in a copy of `vrfirst6` with real keys, on main: a Cogwheel Shift-clicked on the belt's north face is set at 1727 -279 -3747. On the dropped fix's branch the same click at 1726 -279 -3747, under the Large Cogwheel, set nothing. The copies were deleted.

Known issues: none.
