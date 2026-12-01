## Tests: two bodyPush tests no longer share a spot, and the spot check follows helpers to any depth (2026-11-30)
- **What changed:** the owner's answer to row n1201a-t-spot-clash ("Move one test to a free spot and teach the spot check the helpers").
  - `AeronauticsGameTests.aBodyKeepsTrackOfAShipBeforeTouchingIt` moves from X 186,400 to X 187,600. Before, it built its ship at the same spot as `aShipPullingAwayIsNotPushed`, in the same batch (`bodyPush`), so one could clear or take the other's ship. No other test has a cube near (187,600, 200, 0): the tractor beam tests at 187,600 to 187,680 are at Y 300, in another batch.
  - `GameTestSpotsTest` missed the clash because it worked a helper's spot out through one helper only. `aShipPullingAwayIsNotPushed` calls `catching`, which passes its spot on to `bodyAtAShip`, which clears it. Now a helper's parameters are worked out through any chain of helpers of the same class, up to 4 deep, with each helper's parameters holding what the test gave them on the way. A helper can pass its own `pos` on to another helper's `pos`.
  - Three fixes to its reading were needed for that, each also covered by the unit fixture:
    - a call of an overloaded helper goes only to the overload with as many parameters;
    - the comma inside a type argument (`BiConsumer<ServerLevel, BlockPos> extra`) no longer splits a parameter in two;
    - a comma inside a string (a failure message passed to a helper) no longer splits an argument.
  - The same test reaching a helper twice the same way counts once.
  - In the 11 GameTest classes where the count changed, the check now works out 264 spots, against 190 before, and leaves out 30 calls, against 68. This was measured with a throwaway test, not kept. No class lost a spot it had. No other clash showed up.
- **Tests:**
  - `GameTestSpotsTest`: 8 of 8 pass on the branch. Its helper fixture gained a test reaching a helper through two others, an overload, a type argument with a comma and a string with commas.
  - `tools/heavy.sh tools/gametest.sh aero aBodyKeepsTrackOfAShipBeforeTouchingIt,aShipPullingAwayIsNotPushed,aPushGoesByTheClosingSpeed`: all 3 passed.
  - `./gradlew fastTest` passes.
  - Faults: 4 of 4 caught (one `tools/fault.py` chain, unit `*GameTestSpotsTest`).
    - The old X 186,400 put back. `noTwoGameTestsClearTheSameBlocks` fails with "AeronauticsGameTests.aBodyKeepsTrackOfAShipBeforeTouchingIt (186400, 200, 0) radius 10 and AeronauticsGameTests.aShipPullingAwayIsNotPushed (186400, 200, 0) radius 10", naming both tests. The whole message was read in a run by hand, because fault.py prints only its first line.
    - Helpers followed 0 deep. `aHelpersParameterIsWorkedOutFromTheTestsThatCallIt` fails: the list of spots differs.
    - Commas in strings splitting arguments again. Same test fails.
    - Commas in type arguments splitting parameters again. Same test fails.

## Decisions pending (for the owner)
- None.
