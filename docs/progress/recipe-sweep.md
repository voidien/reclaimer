## Every Replicator recipe is made in a test
- `RecipeSweepGameTests.everyReplicatorRecipeDelivers` makes every loaded recipe the way a survival player does, and checks it took the dust and items and delivered what it says. Before this only sections and modules were made, by `ObtainabilityGameTests`.
- `everyReplicatorRecipeFileIsValid` reads every file, including the shell prices a config setting keeps unloaded, for a milestone, a tab and a price a body can hold.
- It hands over what a recipe costs, so it says nothing about whether a player can reach one.
