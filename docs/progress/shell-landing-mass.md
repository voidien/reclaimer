## A shell's hard landing pushes a deck by its body's mass (2026-11-15, tests only)
- Closes the "`BodyHost`'s mass" part of the known issue of "Ships: a mob's hard landing pushes the deck too": "No test of its own: `Hold.sweptDown` (a braking mob), a `BodyHost`'s mass, and a held slime's real hop". The braking mob and the slime's hop are still untested: the mob test's deck is turned 90°, so a chicken's braking along the world's down does not run along its frame.
- `HeldPlayerGameTests.aShellsHardLandingPushesTheDeckByItsBodysMass` (main suite, batch `held_shell_landing_push`, at 319,200 / 3,000): on the mob test's 5 x 5 deck turned 90°, a Drone shell (`BodyHost.spawn`, no owner) is held ten blocks up, already going down the frame at 10 blocks a second, and lands through its own ticks; then a cow does the same. Each landing moves the sleeping deck along its own down, and the shell's push against the cow's is what their push masses say (`ShipPushMath.pushMass` of the Drone's `Bodies.stats` mass and of the cow's box), within a factor of two. A shell lives but is no `Mob`, so `ShipPush.landingMass`'s `BodyHost` rule is all it weighs.
- **Seen to fail** (`tools/fault.py`, 2 of 2 caught, both in `ShipPush.landingMass`): the `BodyHost` rule taken out (a shell weighs nothing): "a shell's hard landing did not push the deck: the deck's speed along its down: 0.0000 b/s more"; a shell weighed by its box as a mob is (`ShipPushMath.mobMass`) in place of its body's mass: "a shell did not push by its body's mass: the deck's speed along its down: 0.0413 b/s more", outside the window the push masses give.
- `HeldDecks.heldAt` adds the entity to the level only if it is not there already: `BodyHost.spawn` adds a shell itself.
- Docs: `docs/design/ships-and-stations.md`, the landing push line, names the test.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
