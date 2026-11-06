## A milestone criterion's bare type is ours
- **Why:** a rule break the repository review found (extensibility rule 9: ids default to our namespace when bare). `MilestoneCriterion.CODEC` read its `type` with the registry's own codec, so a datapack milestone with `"type": "dust_collected"` looked for `minecraft:dust_collected` and failed to load.
- **Done:** `ModCodecs.byName(registry)`, a code registry's entry read by id with `ModCodecs.ID` and written with its full id; `MilestoneCriterion.CODEC` dispatches on it. Full ids read as before, and generated milestones are unchanged. Row in `docs/design/extension-points.md`.
- **Test:** `ExtensionGameTests.aBareCriterionTypeIsOurs`: `dust_collected` reads, is written back as `void_reclaimer:dust_collected`, and an unknown type is refused.
- **Fault checked:** `MilestoneCriterion.CODEC` back on the registry's own `byNameCodec()`: caught ("a bare type was refused: Unknown registry key ... minecraft:dust_collected").
