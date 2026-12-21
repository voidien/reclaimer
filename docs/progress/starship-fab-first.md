## Replicator: starship-fab-first, the Starship hint names the Fabricator first (2026-12-20)
- The 12-20 survival playthrough (item 57): after Expansion the pinned objective reads "Starship, 0 of 4 items made; next: Coolant Frame Plate", and its hint (the Replicator's objective panel and tooltip) said "Reach Expansion, mine a rock for andesite and iron, and make a Coolant Frame Plate, ...", with no word that all four are made in Create machines (Mechanical Press, Deployer) that come from a Fabricator, itself made at the Replicator.
- `milestone.void_reclaimer.starship.hint` now reads "Reach Expansion, make a Fabricator at the Replicator and a Mechanical Press and a Deployer in it, mine a rock for andesite and iron, and make a Coolant Frame Plate, a Carbon Composite Plate, a High-Efficiency Solar Cell and a Micro-Alloy Sheet" (ModLangProvider; `en_us.json` edited by hand to the same string; `docs/recipes.md` rebuilt by `tools/progression.py`; `docs/design/ui.md` quotes it).
- Tests: `CodexEntryTest.theRockPageOpensWithTheMechAndGivesTheThread` also checks the Fabricator comes before the plates. Fault (`tools/fault.py`, the old hint back in `en_us.json`): caught.
- Not seen in a client: wording only; to be looked at in this stretch's client pass with the other wording fixes.

## Decisions pending (for the owner)
- (n1220d-da-starship-fab-first) Decided alone (hint wording): the Starship hint names the Fabricator and its Mechanical Press and Deployer before the rock and the four items. Undo it: the old hint.
