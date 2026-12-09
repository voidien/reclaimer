## Data: TFMG plastic and Carbon Thread make Carbon Composite Plate, a second route (2026-12-09, plastic-composite-plate)

- The create plan's `plastic-composite-plate` (the owner's answer n1207b-big-swaps, IDEA-006: "a plastic composite: TFMG plastic and Carbon Thread make Carbon Composite Plate"). A Create recipe, `create/carbon/carbon_composite_plate_from_plastic` (`ModCreateRecipeProvider.carbon`): one plastic sheet (`#c:ingots/plastic`, TFMG's tag for its Plastic Sheet) and one Carbon Thread, compacted in a Basin under a Press with no heat, make one Carbon Composite Plate, under the `carbonChain` toggle. The paste route (Carbon Paste in a Press) stays; neither is required over the other.
- Tests: `MaterialsGameTests.plasticAndCarbonThreadCompactIntoACompositePlate` (the recipe unheated, no fluid, a TFMG plastic sheet and a Carbon Thread in, one plate out; the paste route still presses Carbon Paste); the recipe joins `everyChainRecipeLoadsAsItsCreateType` and `itemResultsAreTheDocsItems`, and `BasinRigGameTests.everyCompactingRecipeRuns` runs it on a real Basin and Press.
- Seen to fail (`tools/fault.py`, 3 of 3 caught, in the generated recipe JSON): the plastic input swapped out ("the first input takes no TFMG plastic sheet"), the thread swapped out ("the second input takes no Carbon Thread"), compacting swapped for mixing ("made by create:mixing, not compacted"; caught once the test asserted the recipe type, 8b76ec11e)
- Docs: `docs/design/machines-and-materials.md` (the carbon chain), `docs/recipes.md` (regenerated).
- Not seen in a client: a recipe, shown in JEI's compacting category like the others.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208k-plastic-plate-numbers) Numbers and machine: one plastic sheet and one Carbon Thread make one plate, compacted unheated (the plan left the machine and numbers to the owner; the safest is one for one, near the paste route's cost). Default: these.
