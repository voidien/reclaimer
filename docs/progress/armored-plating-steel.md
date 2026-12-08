## Data: steel makes Armored Plating, a second route (2026-12-08, armored-plating-steel)

- A second Fabricator recipe, `fabricator/armored_plating_from_steel`: 4 hull plating and **1** steel ingot (`#c:ingots/steel`, TFMG's) for 4 Armored Plating, where the iron recipe takes 2 iron ingots; the same dust, energy, time and Expansion milestone (the owner's answers of 2026-12-07, IDEA-006, and of 2026-12-08 in the stretch's briefing: "1 steel"). The iron route stays.
- Test: `HullGameTests.armoredPlatingTakesOneSteelOrTwoIron` (both routes give the same, cost the same but for the metal; the steel one takes one TFMG steel ingot, the iron one still two iron and no steel).
- Docs: none changed; `docs/recipes.md` lists no Fabricator recipes.
- Not seen in a client: a recipe, shown in JEI like the iron one.
- Faults caught (`tools/fault.py`, in the generated recipe): the steel count 1 to 2 fails the test ("the steel route does not take one steel ingot").
- Known issues: none.
