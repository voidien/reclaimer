area: Body (`body/`, rendering, G-force, wear)
reachable: unchecked
status: open
checked: 2026-12-22

After a change of dimension a body stays in the pose it had, for as long as the player had been in the old one. `BodyAnimatable.pose` keeps a `Motion` for each entity id, and holds a pose until `heldUntil`, a tick of the entity's own age; the player that arrives has the same id and an age of 0, so no new pose is taken until its age passes the old one (low power still is). Seen once in the test client with the knight as the Mech's body (2026-12-22, `knight-rig`): flying to the right, then sent to Ruined Earth and back, it stood still in its flying pose with its thrusters lit for the rest of the look. The code is the same for every body. A `Motion` whose tick is past the entity's age should start afresh. Not tried with today's Mech.
