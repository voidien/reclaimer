## ship-meets-walker: a ship that moves into a body held in the world's frame pushes it aside (2026-11-28)

The owner's answer on row `n1128o-ship-meets-walker` (2026-11-28): "Push it aside, as a body that isn't held is pushed". A body held to the world's blocks (walking with Mag Boots on a station, say) is moved by its hold alone, and a ship's blocks are not in the world, so a ship that flew into it went through it and left it standing inside the hull.

- **`Holds.worldNear` for the world's frame** now gives the ships near the body (`Holds.shipParts`, new): each ship whose box meets the reach, its blocks there as boxes in the world's coordinates, turned and placed by that side's pose through `BoxCollision.onShip`, the same boxes a body that isn't held meets. For a ship's frame it gives the world's blocks as before. So everything that already met "the other frame's blocks" meets them here too: the push out of a block that moved into the body (`pushFromWorld`, a tick's push at most, `BodyBoxes.MOST_PUSH`), the sweep (a held body walks into a hull as into a wall, and can stand on one), the ground probe and the fit check.
- A ship that would push the body into the world's own blocks passes through it instead, as the world already passes through a body a ship pushes into it (the existing rule in `pushFromWorld`).
- Where no ship is near, `shipParts` is empty and a world-frame hold moves exactly as before.
- **Test.** `HeldWorldGameTests.aShipThatMovesIntoABodyHeldInTheWorldPushesItAside`: a one-block ship moving at 2 blocks a second along a world wall into a pig held on the wall in the world's frame; after 25 ticks the pig has been pushed along and the ship is not in it.
- The known-issues line (Held bodies 3.3) is narrowed to what is not tested: a ship faster than a tick's push, and no speed given to the body pushed. `docs/design/ships-and-stations.md`, "Held bodies, the world's own frame", says so.

- **Review** (the reviewer agent, as it changes held-body movement): the transform matches `BoxCollision.onShip`, and the 8-corner hull of the reach can only take in extra plot blocks, never miss one. Its first copy of that transform now calls `BoxCollision.onShip` instead, so a turned or scaled ship meets the body as it meets anyone else; a turned one-block ship would look the same under either turn, so the test keeps an unturned one. Three paths that still see only the world's blocks, and the cost of the Sable lookup, are a new known issue (`docs/known-issues/ship-meets-walker.md`): letting go is not lifted clear of a hull, the sneaking edge stop is off near a ship, and a moving deck does not carry the body. Not seen with a player: the client pushes by its own pose, so expect corrections while a moving ship touches a held player.

Faults caught: 1 of 1: `Holds.worldNear` giving no ships for the world's frame (the ship went into the pig, which stayed where it began).

Not seen in a client: the push is the hold's own sweep on each side; the test reads it on the server.

## Ideas for the owner
- (n1128f-debug-held-ships-near) **`debug held` says how many ship blocks a world-frame hold meets** ("ships near: N parts"), so a body passing through a hull can be told from no ship found. From the review.
- (n1128f-scene-ship-against-rock) **A `scene` that docks a ship against a rock with a world field**, to replay the three open paths of this change in a client. From the review.

## Decisions pending (for the owner)
- (n1128f-world-hold-on-deck) A body held in the world's frame that stands on a moving ship's deck stays where it is while the deck slides away. Default taken: it does not ride it (as built); asked: ride it by the deck's speed in the world's frame, or go over to that ship's frame. On the Running page.
