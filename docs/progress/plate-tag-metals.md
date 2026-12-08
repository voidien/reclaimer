## Data: TFMG's metal plates count as our Plate (2026-12-08, plate-tag-metals)

- `#void_reclaimer:components/plate` gains the optional `#c:plates/steel`, `aluminum`, `cast_iron`, `lead` and `nickel` (TFMG's Heavy Plate and its aluminium, cast iron, lead and nickel sheets), beside iron, copper, brass and gold (`ModItemTagsProvider`; IDEA-006, the owner's answer of 2026-12-07: a second route for a player who runs TFMG's lines, never required). Every recipe that asks for a Plate takes them, and a job still spends our own Plate first (the tag's order).
- Test: `ComponentGameTests.tfmgPlatesCountAsAPlateInTheFabricator` (each of the five counts as a plate; the Fabricator's Motor takes a steel plate for its Plate and still takes ours).
- Docs: `docs/design/machines-and-materials.md` (Components: what a plate is).
- Not seen in a client: a tag, no screen changed.
- Faults caught (`tools/fault.py`, in the generated tag): `#c:plates/steel` misspelt fails the test ("tfmg:heavy_plate is not a plate").
- Known issues: none.
