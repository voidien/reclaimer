## fab-craft-tag-order: a Fabricator crafting job spends a tag in the tag's own order (2026-11-28)

The known-issues sweep (the owner, 2026-11-28: worst for a player first, one branch per issue), L138. Since `pay-order` (2026-11-23) our own recipes spend an input a tag can pay in the tag's order (a Circuit takes our Plate before a brass sheet), storage before the body's pockets. A vanilla or Create crafting recipe run as a Fabricator job still took whatever vanilla's recipe book picked, which goes by item number: a recipe taking `#void_reclaimer:components/plate` could spend a brass sheet with a Plate beside it.

- **`Fabricator.plan` (crafting recipes).** Vanilla's recipe book still says whether the recipe can be paid. Each ingredient then takes its slot by `byTagOrder` (new): the storage's slots before the body's, the ingredient's own list (a tag's order) inside each part, slot order within one item, and the first of those that leaves the rest of the recipe payable (asked of the recipe book over what is left), so a tag never takes the one item another ingredient needs (`aTagNeverTakesWhatAnotherIngredientNeeds` still holds). Where no choice leaves the rest payable, which only a different count could give, the recipe book's own pick is taken as before. `StorageCrafting.craft` passes the storage's slot count.
- `RecipeInputs.rank` is public, so both spend by the same rank.
- Known issues: L138 is deleted.
- **Test.** `FabricatorGameTests.aCraftingJobSpendsATagInItsOwnOrder` (at 275_900 80 0), with two GameTest-pack tags of oak and birch planks in either order and a crafting recipe for each: carrying two of each, the birch-first recipe takes a birch plank and the oak-first one an oak plank (the recipe book alone takes the same plank for both).

Faults caught: 2 of 2 (`tools/fault.py`): the tag's own order dropped from the sort of payers (`aCraftingJobSpendsATagInItsOwnOrder`: a tag of birch, then oak, left 1 oak and 2 birch, not 2 and 1), and every choice counted payable with the fallback finding nothing (`aTagNeverTakesWhatAnotherIngredientNeeds`: the picker recipe read MISSING_ITEMS).

Not seen in a client: no text changed; what a job takes is read in the GameTest.

## Decisions pending (for the owner)
- None.
