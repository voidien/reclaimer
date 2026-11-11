## Held bodies: the player's lap round an asteroid, and the look kept over an edge (2026-11-11)
The lap test the plan's step 3.2e still owed, with a player. Writing it found a fault, fixed here.

- **GameTest** `HeldWorldGameTests.aPlayerWalkingRoundAnAsteroidKeepsItsLook` (batch `held_world_player_lap`, X 333,400): a Mech on foot on a rock seven blocks across, a point field at its middle, looks east and level and holds forward. It walks over the edge, down the east face, under the rock, up the west face and back onto the top. Every tick its look is level across its box's up within 1°, and at the end it is within 1° of east laid across its up (0.006° measured).
- **The fault:** going over to another face makes a new hold, and the new hold began with no look in the frame. The world view stood still for that tick while the box turned (1.9° at each edge at walking pace, so about 7° a lap), and on the server the look stayed lost. `Holds.keepLook` hands the old hold's look to the new one, measured about the new face, in the server's rule and in the client's handling of the server's word. Another frame's hold still starts with none.
- Fault-checked two ways: without `keepLook` ("lost its look going over an edge"), and without the carry after a move ("did not stay level").
- `HANDOFF.md` and the plan now say 3.2d, 3.2e and 3.3 are on main; next is 3.4, which waits for the owner.

## Known issues
- The client's side of `keepLook` is the same helper but no test drives it: a lap walked in the game is still worth a look (the camera should not hitch at a rock's edge).
