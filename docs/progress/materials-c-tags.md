## Data: our materials and fluids take shared `c:` tags (2026-12-08, materials-c-tags)

- IDEA-006's Create data PR (the owner's rule of 2026-12-07, "our materials take shared `c:` tags"): `ModItemTagsProvider.SHARED` puts eight materials in their `c:` tags (`c:ingots/doped_silicon`, `c:ingots/void_alloy`, `c:dusts/silicon`, `c:dusts/carbon`, `c:plates/micro_alloy`, `c:plates/carbon_composite`, `c:gems/graphite`, `c:strings/carbon`), and every fluid bucket goes in `c:buckets/<name>`. `ModFluidTagsProvider.sharedName` names a fluid by its id less a trailing `_gas` or `_fluid`; every fluid but hydrogen and oxygen (tagged already) now takes `c:<name>`, and `c:liquid_silicon` also holds `tfmg:liquid_silicon` (optional), so TFMG's and ours stand in for each other.
- Tests: `MaterialsTaggedTest` (unit; reads the generated JSON, and guards every material-shaped id in `ModMaterials` so a new one must get a tag; `plate` and `coolant_frame_plate` are exempt by name) and the GameTest `MaterialsGameTests.ourMaterialsAndFluidsAreInTheirSharedTags` (the tags as the game loaded them, TFMG's Liquid Silicon included).
- Faults caught (`tools/fault.py`, in the generated JSON): Carbon Thread's tag holding the Plate instead fails the unit test; `tfmg:liquid_silicon` misspelt fails the GameTest ("TFMG's Liquid Silicon is not in c:liquid_silicon").
- Docs: `docs/design/extension-points.md`, "Shared `c:` tags", lists what is tagged.
- Not seen in a client: tags only, no text or look.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208a-fluid-c-names) The fluids' shared names, taken as defaults since tags are the owner's call: `c:coolant`, `c:purified_water`, `c:nebulite_propellant`, `c:liquid_silicon`, `c:bio_nutrient_slurry` (each fluid's id less `_gas`/`_fluid`), and their buckets under the same names in `c:buckets/`; only Liquid Silicon is shared with another mod's fluid (TFMG's), as answered on 2026-12-07.
