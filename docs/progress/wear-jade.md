## Jade says a worn block's condition (2026-11-19)

The approved idea `n1117k-wear-jade` (the owner, 2026-11-19, the ideas page): the cracks are drawn since block wear PR 4, and Jade said nothing.

- `compat/jade/VoidReclaimerJadePlugin`: a third provider, `WearLine` (uid `void_reclaimer:wear`, on every block), adds "Condition: worn" (yellow), "Condition: damaged" (gold) or "Condition: failing" (red) under a block's name, read from its state's `BlockWearStage.STAGE`, so an addon's block that wears gets it too; a whole block, or one that doesn't wear, says nothing. The words and colours are in `compat/jade/WearCondition`, apart from Jade's classes.
- Lang (datagen): `jade.void_reclaimer.wear.worn`, `.damaged`, `.failing`, and the Jade config switch `config.jade.plugin_void_reclaimer.wear`.
- Test: `WearConditionTest.jadeSaysEachStageOfWearAndNothingOnAWholeBlock`.
- Seen to fail: 4 of 4 faults caught, by hand through the `fastTest` filter: worn given the damaged key, a whole block given a line, damaged in yellow, failing given no line.
- Client look: `quick.sh` in deep space, a Dark Hull Plate set with `/setblock ... [wear=N]` at eye level: "Condition: failing" in red and "Condition: worn" in yellow under "Dark Hull Plate", and no line at wear 0.
- Jade sees a block on a Sable vessel only with the separate Jade Sable Compat add-on, as for the machine lines; not looked at on a vessel.
- Docs: `docs/design/plans.md` (block wear, "Seeing it"), `docs/design/extension-points.md` (the Jade providers), `docs/design/structure.md`; `docs/approved-ideas.md` drops the row.
