## Tests: perf_hatches sizes its hatch doors as a hand placing them does (2026-12-10, perf-hatches-formed)

- The owner saw the Iris Hatch airlocks of `perf_hatches` look broken after a perf sweep. They were: the scene set each door block by block (`PerfScenes.hangar`), and a hatch door is sized only when a segment is placed by hand (`setPlacedBy`, `IrisHatches.settle`), so every one of the 36 iris segments was a door of its own, 1 x 1, and drew its own small iris, dark at its middle (`scene-unformed.png` in `~/Projects/reclaimer-audit/solo-1210b/iris/`). Nothing in play was wrong: a hatch placed by hand, and the showcase's `hatches` exhibit (which tells its doors they were placed), are sized. The scene now tells one segment of each airlock and of each Sliding Hatch door it was placed, as the exhibit does, so each airlock is one 3 x 3 iris drawn from one segment, and the scene measures hatches as a player builds them. Its chat line says so ("each iris draws its blades each frame from one of its segments").
- The scene's frame cost changes with it: `render/IrisHatchRenderer` ran 36 times a frame, one iris a segment; now 4, one an airlock. Numbers taken before this change are not comparable for the hatches.
- Test: `PerfScenesGameTests.thePerfHatchesSceneIsOneHangarWithItsShutDoorsEvenBuiltTwice` now also checks that the hangar's Iris Hatches draw as 4 irises of 3 x 3. Fault, caught: the airlocks not told they were placed (36 irises of 1 x 1).

## Decisions pending (for the owner)
- `n1210p-da-perf-hatches-formed` (test tool, decided alone): `perf_hatches` sizes its doors as a hand placing them would, so it measures 4 irises, not 36 one-block ones.

Known issues: none.
Not seen in a client: the scene's chat line changed (a debug scene's own text); the shape of the airlocks is held by the GameTest.
