## Blueprints: the Fabricator makes the Empty Schematic (2026-11-15, build-order step 6, PR 2)
- Saving a blueprint takes Create's Empty Schematic (`#void_reclaimer:saves_blueprints`), which Create makes from paper and light blue dye; space has neither, so it was out of reach in survival. `fabricator/empty_schematic` makes one from 2 Silicate and 4 Carbon dust, with no milestone, so it opens with the Fabricator at First Dust (`datagen/ModRecipeProvider`).
- `BlueprintGameTests.theFabricatorMakesWhatSavesABlueprintFromTheStart`: some Fabricator recipe with no milestone and no item inputs makes an item of the tag. It asks the tag, not the item, so a pack that swaps the item keeps the test meaningful.
- **Seen to fail** (`tools/fault.py`, cold): with the generated recipe's result changed to paper, it failed with "no Fabricator recipe open from the start makes an item of #void_reclaimer:saves_blueprints from dust alone".
- `tools/reachability.py`: `create:empty_schematic` is now reachable; 438 Create items in every scenario (was 437). `docs/progression.md` has a Decisions row, and `ships-and-stations.md`'s Blueprints section says it is built.

## Known issues
- The price is a placeholder.

## Decisions pending (for the owner)
- **The Empty Schematic's recipe** (Running page row `n1115b-empty-schematic`): default taken, the Fabricator from the start, 2 Silicate and 4 Carbon dust. Other choices: a milestone gate (for example after the first ship is assembled), or paper and dye recipes of their own.

## Ideas for the owner
- None new.
