## Tests: the scene-arrival test waits for its chunks in real time (ring-arrival-real-time)

2026-12-10, a red `main` fixed at its root (GitHub run 48579318908 on 475477717, seed 1196717937): `theSceneCommandMovesThePlayerFirstAndBuildsOnceTheChunksAreLoaded` failed "the ring was not built in 239 server ticks ... chunks loaded since server tick -1", its 239 ticks gone in 130 ms, and `aRingBuiltWhereNoOneStandsDocksAndTurnsOnceItIsLoaded` failed after it, finding nine ships.

## What was built
- The test's watch holds each tick of its wait to 20 ms of real time at the least: the GameTest server ticks unthrottled and chunks load in real time, so a wait counted in ticks could end before a slow machine had loaded one chunk.
- The watch now waits as long as the scene may (600 ticks, one constant for both, plus the grace and 20); it gave up at 240 polls while the scene still waited. The test's timeout goes from 1,300 to 1,600 ticks to hold it.
- A watch that gives up clears the waiting scene (`SceneArrival.clear`), so the ring is not built later into the next ring test's batch: the cause of the second failure.

## Decisions pending (for the owner)
- None.

Not seen in a client: test code.
