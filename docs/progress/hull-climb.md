## 2026-12-24: a Mech climbs Hull Rungs, and holds on to a Grab Rail (`hull-climb`)
- The owner's answers of 2026-12-24 on the agent board: rungs "Yes, like a ladder" (n1224k-rungs), and a Grab Rail "In a gravity they can, in zero g they shouldn't" (n1224k-hold).
- A body with weight, on Earth or held in a ship's frame, climbs rungs that run up its wall, and a rail on any wall whichever way it lies, at a ladder's pace; sneaking holds on. On a ship its way up is the world's, or the frame's for a body held in it.
- One in zero-G, on its thrusters or in creative flight passes through as before: a ladder would hold it back as it flies past a hull (`hull/ClimbPieceBlock.isLadder`). So both are in no `minecraft:climbable` tag: a mod that asks only the tag sees no ladder.
- Their texts say so. No recipe, price or save changed.
- Tests: `HullDetailGameTests.aBodyWithWeightClimbsRungsAndARail`, `rungsOnATippedShipClimbTheWorldsWay`, `HeldPlayerGameTests.aHeldPlayerClimbsRungsAndARail`.
Client look: a Mech on Earth, first and third person (`climb-*.png`): 3 seconds of W took it 6 blocks up the rungs and as far up a wall of rails that lie across, and sneaking held it still to the last digit. Zero-G was not looked at; the tests cover it.
