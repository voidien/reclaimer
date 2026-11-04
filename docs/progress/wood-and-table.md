## No crafting table, and wood from the Replicator
- The vanilla crafting table's recipe is gone (the owner's answers of 2026-11-04): datagen writes `minecraft:crafting_table` over with the same recipe behind the new `materials.craftingTableRecipe` toggle, off by default. The Fabricator crafts instead; a table found in a wreck still works, and a pack or player who wants the recipe back turns the toggle on.
- The Replicator makes oak logs, and oak planks four at a time, from 8 Carbon each at First Dust (placeholder prices): space has no trees, and planks feed most early Fabricator recipes.
- Test: `FabricatorGameTests.noCraftingTableButWoodFromTheReplicator`.

## Decisions pending (for the owner)
- **Wood prices:** a log and four planks both cost 8 Carbon, 20 s, so a log turned into planks in the Fabricator comes to the same. Only oak for now; other woods would be more recipes of the same.
