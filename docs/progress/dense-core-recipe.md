## Gravity Generator: built round a Dense Core (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (aitu) and at the briefing: the plain Gravity Generator needs ONE Dense Core added to today's cost.

- **Recipe:** the Replicator's Gravity Generator now takes 1 Dense Core with its 90 / 60 / 30 / 60 dust and 120 s, still at Starship. No other price changed.
- **Where a Dense Core comes from:** the middle of a big asteroid generated since the Dense Core landed. `tools/reachability.py` counts it among what deep space gives; `docs/reachability.md` is unchanged, `docs/recipes.md` shows the new input, `docs/progression.md` names it in the Starship row.
- **Text:** the Replicator's description line for the generator says it is built round a Dense Core and where one is found.
- Files: `datagen/ModRecipeProvider.java`, `datagen/ModLangProvider.java` and the generated recipe and lang, `tools/reachability.py`, `GravityGeneratorRecipeTest` (new), `docs/progression.md`, `docs/recipes.md`, `docs/design/world-and-dust.md`.
- **In-game check:** at Starship, open the Replicator's Blocks tab: the Gravity Generator lists 1 Dense Core and cannot be queued without one; with one carried it builds and the core is used up. JEI shows the same input.

### Decisions pending (for the owner)
- **A world made before the Dense Core has none in the rocks already generated**, so there a first Gravity Generator means flying to rocks in chunks nobody has loaded yet (or the one-time swap offered in the Dense Core note). Default: leave it; say if old worlds should get the swap.
