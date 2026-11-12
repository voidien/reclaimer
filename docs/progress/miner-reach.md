## A miner's reach is outlined (i164, 2026-11-12)

- **What:** holding a Helper Drone item draws, round its own mine point and each placed miner's, a faint outline of where the drone looks for rock, so the player sees which rocks it will take.
- **How:** `LinkMarks.mineReach` gives the cube (`helper.mineRadius` blocks each way); `HelperDrone.findRock` walks it and `HelperLinksRenderer.links` draws it at 0.4 of the marks' own strength, so the drawing and the search can't drift apart. `LinkMarksTest.aMinersReachIsTheCubeRoundItsMinePoint`.

- **A box, not a sphere (the owner's answer of 2026-11-12):** the idea said a faint sphere, but the drone searches a cube (17 blocks wide at the default radius of 8), so the outline is that cube.
- **Seen in the client:** a Helper Drone item given with a mine point 12 blocks ahead (`/give @s void_reclaimer:helper_drone[void_reclaimer:helper_links={mine:[I;300,101,312]}]`) drew the faint box round the bright mark. A placed miner's box was not looked at.
