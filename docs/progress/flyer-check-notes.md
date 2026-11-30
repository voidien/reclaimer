## Docs: Sable does not carry a flyer with a vessel, measured in a client (2026-11-30)
- **What changed:** the owner's "Build it" on row `n1130w-sable-tracked-flyer-check` (the briefing of 2026-11-30): settle once, in a client, how Sable moves a flyer it tracks to a vessel. In the test client (`scene ship`, dampener off, the player's place read with `/data get entity @s Pos` each second after `debug shipspeed 10 0 0`): a flyer that had thrust down onto the keel, which Sable then counted as on the ship (`debug flight`), stayed exactly where it was when the ship was set going, and Sable let it go once the ship was 23 blocks on; a flyer put on the keel's top by `/tp`, or hovering 0.3 blocks over it, was never counted as on it, and the ship left it the same way. So the code's belief holds: a flyer keeps a ship's speed only in its own momentum (`ShipFrame`), and a move of a ship by no flight carries its riders itself (`Jumps.carry`). The result is in `ship/motion/CLAUDE.md` and, in full, in `docs/design/ships-and-stations.md`, "The ship layer"; to make room in the area file (its cap is 3,000 characters), the physics step's order moved from it to that section word for word, the area file keeping the rule and a pointer.
- **Also read (for the catch-up's kick):** Sable's hook on the client's teleport handler (`sable$onHandleMovePlayer`, `javap` only) moves a position lying in a sub-level's plot into the world and sets no speed, and it cancels nothing, so a hook at the handler's tail always runs.
- **Known issue narrowed:** `bh5-catchup-on`, to the look of a real catch-up's kick in a client.
- **Tests:** docs only.

Client look: the measurement above (2026-11-30, the test client in w23, with the teleport fix of client-teleport-no-g built in, which touches only the client's G-force track).

- Closes: n1130w-sable-tracked-flyer-check

## Decisions pending (for the owner)
- None.
