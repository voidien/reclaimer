## Debug: `scene orbit hole aboard` seats you at the deck's Helm (2026-12-12, orbit-scene-helm)
- The owner's Build it on `n1212c-idea-orbit-scene-helm`: round the nearest small real black hole, `scene orbit hole aboard [radius]` now seats the player at the Helm of the chosen deck once its field is up (`OrbitScene.seatAtHelm`, as `scene orbit rock aboard` seats), ready to fly it round the hole; chat says "Seated at the Helm of Hole Orbit Test N" and the lap. Where it cannot (no Helm aboard, or its chair taken) it says so and stands the player on the deck held, as before. `scene orbit aboard` round the test hole, `scene orbit hole shell` and `scene orbit launch aboard` are unchanged.
- Docs: the `scene orbit hole` row of `docs/debug-commands.md`, and `OrbitScene`'s javadoc.
- Tests: `OrbitSceneHoleGameTests.theHoleSceneAboardSeatsThePlayerAtTheHelm` (Aeronautics suite, a batch of its own): within 80 ticks of the build the player rides the innermost deck's Helm seat, is its pilot, and is not held standing too.
- Seen to fail: the hole scene's aboard standing the player as before (`tools/ship.sh --faults`), caught by that test.
- Not seen in a client: debug chat only; the GameTest reads the seat.
- Ref: `orbit-scene-helm`.
- Closes: n1212c-idea-orbit-scene-helm

## Decisions pending
- `n1212c-da-orbit-scene-helm` (decided alone, yours to undo: a debug aid) only `scene orbit hole aboard` seats at the Helm; `scene orbit aboard` round the test hole keeps standing the player held, since its checks (float over the deck with the dampener on) need a body on foot; where the Helm can't seat, it falls back to standing. Keep / Undo it.
