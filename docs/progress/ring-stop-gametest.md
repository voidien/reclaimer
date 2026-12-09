## Tests: a stopping ring under a booted and an unbooted body (2026-12-08, ring-stop-gametest)
IDEA-003 (row `n1207a-ring-stop`: bodies let go and drift once the pull is too weak; Mag Boots keep a body on the deck), now tested as built; no game code changed.
- `SpinGravityGameTests.aStoppingRingLetsTheUnbootedGoAndTheBootedKeepTheDeck` (batch `hold_bodies_on`): a walled deck spun at 2.5 rad/s holds a pig to a wall by the spin and a Mech with its thrusters off on the floor, two blocks out, by its Mag Boots (up still the floor's, though the spin alone would take it to a wall). Spun down by a tenth every other tick to a stop: the pig is let go at about 1.33 rad/s, where its pull falls under the hold's keep (0.8 of a quarter g), and drifts with no fall toward the world's down; the Mech keeps its hold and its spot to the hundredth all the way.
- Seen to fail (`tools/fault.py`, 2 of 2): the boots asked only where no spin pulls (spin ranked above the boots: "the Mech not by its boots to the floor"); a held body kept by any pull at all, the hold's keep gone ("the pig was not let go while the ring still turned fast").
- Docs: `docs/design/world-and-dust.md`, "When a ring stops" names the test.
- Not seen in a client: a GameTest only, nothing a player reads.
- Known issues: none.

## Decisions pending (for the owner)
- (n1208j-da-ring-stop-pig) The unbooted body is a pig, as in the other spin tests, rather than a second player with its boots off: a pig needs no stepping and the hold rule takes both the same way. Decided alone, a test.
