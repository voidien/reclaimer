## ship-meets-walker: a ship that moves into a body held in the world's frame pushes it aside (2026-11-28)

The owner's answer on row `n1128o-ship-meets-walker` (2026-11-28): "Push it aside, as a body that isn't held is pushed". A body held to the world's blocks (walking with Mag Boots on a station, say) is moved by its hold alone, and a ship's blocks are not in the world, so a ship that flew into it went through it and left it standing inside the hull.

- **`Holds.worldNear` for the world's frame** now gives the ships near the body (`Holds.shipParts`, new): each ship whose box meets the reach, its blocks there as boxes in the world's coordinates, turned and placed by that side's pose. For a ship's frame it gives the world's blocks as before. So everything that already met "the other frame's blocks" meets them here too: the push out of a block that moved into the body (`pushFromWorld`, a tick's push at most, `BodyBoxes.MOST_PUSH`), the sweep (a held body walks into a hull as into a wall, and can stand on one), the ground probe and the fit check.
- A ship that would push the body into the world's own blocks passes through it instead, as the world already passes through a body a ship pushes into it (the existing rule in `pushFromWorld`).
- Where no ship is near, `shipParts` is empty and a world-frame hold moves exactly as before.
- **Test.** `HeldWorldGameTests.aShipThatMovesIntoABodyHeldInTheWorldPushesItAside`: a one-block ship moving at 2 blocks a second along a world wall into a pig held on the wall in the world's frame; after 25 ticks the pig has been pushed along and the ship is not in it.
- The known-issues line (Held bodies 3.3) is narrowed to what is not tested: a ship faster than a tick's push, and no speed given to the body pushed. `docs/design/ships-and-stations.md`, "Held bodies, the world's own frame", says so.

Faults caught: FAULTS.

Not seen in a client: the push is the hold's own sweep on each side; the test reads it on the server.

## Decisions pending (for the owner)
- None.
