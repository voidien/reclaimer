## A miner's reach is outlined (i164, 2026-11-12)

- **What:** holding a Helper Drone item draws, round its own mine point and each placed miner's, a faint outline of where the drone looks for rock, so the player sees which rocks it will take.
- **How:** `LinkMarks.mineReach` gives the cube (`helper.mineRadius` blocks each way); `HelperDrone.findRock` walks it and `HelperLinksRenderer.links` draws it at 0.4 of the marks' own strength, so the drawing and the search can't drift apart. `LinkMarksTest.aMinersReachIsTheCubeRoundItsMinePoint`.

## Decisions pending (for the owner)

- **The reach is drawn as a box, not a sphere.** The idea said a faint sphere, but the drone searches a cube (17 blocks wide at the default radius of 8), so a sphere would leave out the corners it does mine. Say if the search itself should become a sphere; then the drawing follows.
