## The Mag Clamp has a recipe: Starship, placeholder price (2026-11-16)
The Mag Clamp reached `main` with no recipe, so nothing could make it (the owner's pick on the Next Stretch Calls page: the Starship tier, where ships begin, at a placeholder price). `replicator/mag_clamp` is now a Replicator recipe in the Blocks category, opened by the Starship milestone, 90 seconds: the base price is 60 Metallic, 40 Silicate, 20 Ice and 60 Carbon (a little above the Docking Clamp's 40/30/10/60 and the Asteroid Tug's 50/40/10/60), and it takes two Motors and a Circuit, so the dust paid is 40/28/20/60 (`ComponentPrices.swap`). The one row keeps the base 60/40/20/60 as its second price for a body that holds no components, as every repriced recipe does.

Files: `datagen/ModRecipeProvider.java` (one `replicator(...)` line beside the Docking Clamp and the Tug), the generated `src/generated/.../recipe/replicator/mag_clamp.json`, `gametest/ComponentGameTests.java` (one test), `docs/progression.md` (the Mag Clamp's row) and `docs/recipes.md` (regenerated). `docs/reachability.md` is unchanged: its only difference on this machine was the count of recipes read, which depends on the jars here.

- **Tests:** `ComponentGameTests.theMagClampIsMadeAtTheStarshipFromMotorsACircuitAndDust` reads the recipe by key (result, Starship, Blocks, 40/28/20/60, three component items, the dust-only 60/40/20/60), refuses it a motor short with nothing taken, queues it with the components, and queues it for dust alone with none held.
- **Client look:** none needed; no player text was added (the recipe's description key `replicator.void_reclaimer.description.mag_clamp` was already in the lang file).

### Decisions pending (for the owner)
- `t1116a-mag-clamp-price`: the Mag Clamp's price is a placeholder, taken alone (the owner's briefing answer of 2026-11-16 chose "a little above the Docking Clamp": 60/40/20/60 base, 2 motors and a circuit, 90 s). Other options were the Docking Clamp's own price and a dearer one with a Void Alloy.

### Ideas for the owner
- `b1116-tools` (a test that lists blocks and items with no recipe, failing unless each is on an allowlist with a reason) would have caught this; it is approved and unassigned. The T14 can build it next.
