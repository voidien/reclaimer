## Dense Core: the block (2026-11-10)
The owner's answers on "Stretch Calls 11-10c" (dense-core) and at the briefing: a visible Dense Core block at the middle of each big rock; placed, it makes a small free field.

- **The block** (`void_reclaimer:dense_core`, `asteroid/DenseCoreBlock`): dark violet, glows a little, drops itself. A bare hand or any tool breaks it, slowly (hardness 8). It is not in `#void_reclaimer:asteroid_blocks`, so helper drones don't mine it and rock fracture leaves it.
- **In rocks:** every rock big enough to pull (`naturalGravityMinBlocks`, natural gravity on) is generated with one for the block at its middle. The rock's pull still ends when that block is gone, as before. **Old chunks keep plain rock at the middle** and pull as before; only newly generated rocks have a Dense Core to take.
- **Placed:** a sphere of 8 blocks pulling to the block at a quarter of normal gravity, always on, no power (`gravity.denseCoreRadius`, `gravity.denseCoreStrength`). It works on a ship, turns nothing (a point field has no up) and holds bodies by the same rule as a Gravity Generator's point field.
- **How:** `GravityFields` now lists any block entity that is a `GravityFields.Source` (`made()` gives its field or null); the Gravity Generator and the Dense Core are the two. No data, save or packet change: the Dense Core's block entity keeps nothing.
- **No computer peripheral:** it has no state and no actions. **No recipe:** it is found, not made; the Gravity Generator's recipe takes one in the next PR.
- **Placeholder texture:** `block/dense_core.png` (listed in `docs/art/ASSETS.md`).
- Files: `asteroid/DenseCoreBlock.java`, `DenseCoreBlockEntity.java` (new), `asteroid/AsteroidChunkGenerator.java`, `space/GravityFields.java`, `space/NaturalGravity.java`, `station/GravityGeneratorBlockEntity.java`, `Config.java`, `registry/ModBlocks.java`, `ModItems.java`, `ModBlockEntities.java`, `ModCreativeTabs.java`, datagen (block state, loot, tags, lang) and generated data, `GravityGameTests.aDenseCoreMakesASmallFieldOfItsOwn`, `NaturalGravityGameTests.aBigRockIsGeneratedWithADenseCoreAtItsMiddle`, `docs/design/world-and-dust.md`.
- **Checks:** the four gravity suites, 100 tests green on a fresh world; two faults caught (a Dense Core making no field; the generator not placing one). **Seen in the client:** in newly generated chunks the middle of a giant rock (`asteroid locate giant`, `debug rockwear`) is a Dense Core with its block entity; one placed in open space drew an item in from five blocks.
- A new block entity is listed on the level's next tick, so a placed Dense Core (like a generator) starts pulling one tick after it is set. Also: `docs/ponder-catalog.md` lists it as not worth a scene, and `tools/art/asset_list.py` lists its texture.
- **In-game check:** in a new world fly to a big rock, `debug rockwear` for its core block, dig to it: a Dense Core. Take it and the rock's pull ends. Place it in open space and drop an item beside it: the item drifts in.

### Decisions pending (for the owner)
- **The free field's numbers:** 8 blocks, a quarter of normal gravity. Mine; both are config. Default: keep.
- **Any hand breaks a Dense Core** (slowly), where rock needs a drill. Default: keep; say if it should need the drill or a later tool.
- **Old worlds have no Dense Cores** in rocks already generated. Default: leave them (the rocks still pull). A one-time swap of the middle block when a rock is first measured is possible: say if you want it.
- **A rock's Dense Core also makes its own small field** inside the rock, on top of the rock's pull (never over normal gravity). Default: keep, it is one rule for every Dense Core.

### Ideas for the owner
- `GravityFields.Source` could move to the public API so an addon block can make a gravity field. Not done: it is inside `space/` for now.
