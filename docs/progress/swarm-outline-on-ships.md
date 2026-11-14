## 2026-11-13: The Nanite Swarm's outline shows aboard a ship (`ClientNaniteController`)
A known issue from click rewind PR 2 (2026-11-13): the white outline of the block the Swarm will place was drawn at the target's position as the client has it, which aboard a ship is a place in the ship's plot, far off, so it was never seen there.

- Aboard a ship the outline is drawn where the ship is drawn this frame (Sable's render pose, `ClientSubLevel.renderPose`), turned with it: the target's middle carried into the world, the box turned by the ship's orientation. In the world it is drawn as before.
- **Seen in the test client** (`quick.sh`): a 3 x 3 iron deck made a ship, the Swarm fitted with stone in the off hand, thrusters off, Shift held while aiming at the deck: the outline sits on the deck's edge where the block would go. Client only; nothing to test on the server.
