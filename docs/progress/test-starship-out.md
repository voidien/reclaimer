## 2026-12-22: The Test Starship is gone (body overhaul, step 1: `test-starship-out`)
- The placeholder entity `void_reclaimer:test_starship`, drawn from the owner's first RD starship at the Ship body's scale, is removed with everything that belonged to it: the entity, its item in the creative tab, its renderer and frame cost row, its model, texture and animations, the command `/void_reclaimer starship spawn`, the deep space showcase exhibit `test_starship` (slot 26 is free) and its tests. It only ever checked RD models in the game; the client's photo mode and the Holo Projector do that now.
- The milestone `starship` is another thing and stays, with every recipe behind it.
- A world that has one loses it on load (an unknown entity id), and a stack of the item goes the same way. It had no recipe, so only a creative world can hold one. No code keeps the old id.
- Tests: the tests that go are the entity's own (`StarshipEntityGameTests`, 3, and `StarshipDriftTest`, 4). No new test: nothing is added. `ExhibitsListedTest`, `EveryItemHasARecipeOrAReasonTest`, `DebugCommandsListedTest` and the rest of `fastTest` pass without it.
- Not seen in a client: nothing new is drawn; the item only leaves the creative tab.
- Known issues: none.
