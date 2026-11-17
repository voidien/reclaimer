## 2026-11-16: a test fails for an item no recipe, loot table or reason gives (`b1116-tools`)
The owner approved this on 2026-11-16, after the Mag Clamp reached `main` with no recipe and nothing flagged it. `EveryItemHasARecipeOrAReasonTest` lists every item we register (a block's own item included) and fails for any that no recipe makes and no loot table gives, unless it is on an allowlist with the reason it needs none.

- **What counts as given:** the result of any recipe under `data/void_reclaimer/recipe` (the Replicator's, the Fabricator's, the Create chain's, a kit's, a freezing or hull recipe: any `result` or `results`, whatever its shape), and an item in a loot table. A block's own loot table counts only for an item other than that block, since every placed block drops itself. A block with no item of its own is not an item, so it is not asked for.
- **The allowlist (`NO_RECIPE`, 62 items today), each with its reason:**
  - 41 asteroid rock and ore blocks (`asteroid_*`, `rich_asteroid_*`): generated with the asteroids and mined out of them.
  - 7 buckets of the chains' fluids: filled from the tank or Spout that holds the fluid.
  - 5 wreck blocks (`relic_array`, `relic_casing`, `relic_hull`, `relic_locker`, `relic_seat`): found in the wrecks.
  - 3 old Mass Driver blocks (`kinetic_drive_base`, `magnetic_barrel_nozzle`, `payload_chamber`): no recipe since the Launch Complex replaced them (the note beside `launch_controller` in `ModRecipeProvider`); kept so a saved world loads.
  - `ashen_slag` (the ground of Ruined Earth), `data_core` (a wreck's locker, cut out with the Salvage Tool), `dense_core` (the heart of some asteroids), `carbon_thread` (the Spinner's output) and `quartz_wafer` (a Spout casts it over a Depot): the last two are made by a machine's code, with no recipe file, so a test that reads data cannot see them.
  - `test_starship`: a placeholder hull for checking art, from the starship debug command.
- **Both ways:** an allowlist entry that now has a recipe or loot, or is no longer registered, fails the test, so a reason cannot go stale; and every reason is at least a short sentence.
- **Tests:** four, in `EveryItemHasARecipeOrAReasonTest`. It bootstraps the game's registries (our item classes need them to load), so it is off the `fastTest` list in `build.gradle` like `CodexEntryTest`, and `tools/verify.sh` runs it with `./gradlew build`. Three faults were caught with `tools/fault.py`: the Mag Clamp's recipe result pointed elsewhere (the case this exists for, "no recipe, loot table or reason for 1 items: [mag_clamp]"), an allowlist entry added for an item that has a recipe, and an entry removed.
- **Client look:** no player text, nothing to see in a client.

### Decisions pending (for the owner)
- `t1116a-recipeless-reasons`: which items may have no recipe is my reading of the code and the design docs, taken alone (the list above). Default: as written. Worth a look: the 3 old Mass Driver blocks are still registered and still in the creative tab, though nothing makes them; say the word and they could be removed, or given a recipe.

## Known issues
- It reads the source folders (`src/generated/resources`, `src/main/resources`), found by walking up from the working folder or the test's build output, so it needs a checkout and not a jar.
- A machine's own output (the Spinner's thread, the Spout's wafer) has no recipe file, so it needs a reason here; a machine that stopped making one would not fail this test.
- It does not ask whether a player can reach the recipe (a milestone, a toggle): that is `docs/reachability.md`.

### Ideas for the owner
- None.
