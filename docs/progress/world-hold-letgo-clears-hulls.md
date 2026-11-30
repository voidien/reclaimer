## Held bodies: a body held to the world's blocks, let go on a hull, is lifted clear of it (2026-11-30)
- **What changed:** the rest of the owner's answer on row `n1128o-ship-meets-walker` ("Push it aside, as a body that isn't held is pushed"): a body held in the world's frame meets a ship's blocks as one that isn't held since 2026-11-28, but letting it go lifted it clear of the world's blocks alone (`Holds.liftClear`). One standing on a hull's side face was let go with its world-upright box in the hull, for Sable to kick out. Now a let-go of a world-frame hold lifts it clear of the ships' blocks near it too (`Holds.liftBlocks`: the frame's own blocks, and for the world's frame `Holds.shipParts` over the boxes' reach along the lift). `debug held letgo` and `Holds.letGo` read the same blocks. A ship-frame hold is let go as before.
- **Test:** GameTest `HeldWorldGameTests.aBodyHeldInTheWorldLetGoOnAHullsFaceIsLiftedClearOfIt`: a pig held to the world's frame with east as its up stands on the face of a deck turned on its side, its top facing east; let go, its upright box is clear of the hull.
- **Faults: 1 of 1 caught.** `Holds.liftBlocks` taking only the frame's own blocks for a world-frame hold too (`if (!isWorld(hold.ship))` made `if (true)`): "let go, the pig's upright box is 0.450 into the hull: held true, standing true". `aBodyHeldInTheWorldStandsOnAWall` ran beside it and passed, so the world's own walls still lift.
- Known issues: the ship-meets-walker line keeps only the sneaking player's edge stop near a ship (`Holds.walkSweep`) and the cost of asking Sable for ships several times a tick. `docs/design/ships-and-stations.md`, "Held bodies, the world's own frame", says so.

Not seen in a client: no text changed; the lift is read in the GameTest.

## Decisions pending (for the owner)
- None.
