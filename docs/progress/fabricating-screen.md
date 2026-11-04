## The Fabricator's own recipes in its screen and JEI
- The Fabricator's list now holds its own recipes (`void_reclaimer:fabricating`) beside crafting ones, each once its milestone is reached. What the body can afford counts the dust and the items; a row's tooltip gives each input with what the body carries, the dust against the body's reserve, and the recipe's own energy and time. The list counts again when the dust changes too.
- JEI: a "Fabricator" category for these recipes (dust, energy and time, the milestone, inputs and results), the block as its catalyst. `FabricatingRecipe.getIngredients()` gives the inputs, for recipe viewers and tools.
- Test: `FabricatorGameTests.theListKnowsOurOwnRecipes`, fault-checked on the dust check.
- **Not checked in the client yet:** no recipe of this type ships until the next PR (Crushing Wheels, Electron Tubes), which checks the screen and JEI with real ones.
