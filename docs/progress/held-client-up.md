## Held bodies 3.2b: a client keeps a held body's up itself (2026-11-08)
- A client now sets each held body's exact up before each move from the fields it sees (`Holds.refreshUp`: the pulls of the hold's own ship toward its face, as the rule adds them), so a body walking round a point field turns smoothly between the server's syncs, and the client's own player, which the server tells only when its frame changes, no longer keeps the up it was first held with. Which frame holds a body stays the server's call; a client keeps the last up where none of its frame's fields reaches.
- This clears the known issue in `held-exact-up.md`. Still nothing moves a body by the exact up: the point-field sweep is next.
- GameTest: `aPointFieldKeepsItsUpExactly` also resets the pig's up to the face's axis and checks `refreshUp` brings back the rule's way to 1e-9. Fault-checked: `refreshUp` matching the wrong face (caught). The client call itself (`Holds.travel` on a client) is not seen in a client: nothing on the client reads the up yet.

## Decisions pending (for the owner)
- **On a flat deck, does a point field stand a body along its pull or along the deck?** (made without the owner, held 3.2c, not built yet.) The plan says up = −pull, which is right on a ball. But a point-field generator on a flat deck would then stand a body off the generator's middle tilted toward it, and slide it to the middle. Default taken for 3.2c: follow the plan (along the pull). The other way would use the contact surface's normal where the body stands, and the pull only in the air.

## Ideas for the owner
- **The Mech preset's core can't run its own arms:** its tier 2 limbs come off but won't go back on (`TIER_TOO_HIGH`). A preset with a core that runs it, or tier 1 limbs on it, would stop a new Mech player from losing an arm for good after taking it off. Found while testing the child-socket fix.
- **`debug hold` could print the hold's exact up and its lean off the face in degrees,** for walking a point field by eye in a client test; the server line shows it to one decimal now.
