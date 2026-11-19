## 2026-11-19: pointed dripstone stays put in zero-G
In zero gravity, sand, gravel, anvils and the other falling blocks stay where they are placed (`FallingBlockMixin`). Pointed dripstone did not: it is no `FallingBlock`, so a stalactite whose roof went still fell from its own scheduled tick, then floated off and dropped as an item after 30 s. The known issue line had said so since the Phases list.

- **New `mixin/PointedDripstoneMixin`:** it hooks `PointedDripstoneBlock.tick` just before vanilla's `spawnFallingStalactite` call. In zero-G it cancels the call, so the stalactite and any column under it stay where they hang.
  - Only the fall is stopped. A stalagmite whose floor goes still breaks, because that is about support, not gravity.
  - Outside zero-G, and inside a Gravity Generator's field, vanilla's fall is unchanged.
  - It is registered after `FallingBlockMixin` in `void_reclaimer.mixins.json`.
- **Design doc:** `docs/design/world-and-dust.md` now says that zero-G covers pointed dripstone through this mixin.
- **Known issues:**
  - The dripstone half of the line is gone; modded falling blocks that don't extend `FallingBlock` still detach.
  - New line: a stalactite held this way does not fall when a Gravity Generator lights under it later. `HeldFalling` keeps only real falling blocks, and its sweep forgets anything else. Giving it back would need a check that the stalactite has no roof, so this PR doesn't do it.

**Tests:** `SpaceGameTests.aStalactiteStaysWhenItsRoofGoesInZeroG` (main, default batch, deep space x 10_000, z 48):
- A stone roof with one pointed dripstone under it is built twice: in deep space, and in the overworld test structure.
- Both roofs are removed. After 20 ticks the deep-space one still hangs, with no falling block entity near it, and the overworld one has fallen.
- Log line `DRIPSTONE zero-G:`. Measured: `pointed_dripstone[thickness=tip,vertical_direction=down]` still hung in deep space; the overworld spot was `air`.
- `zeroGravityHoldsEntitiesAndBlocks` still passes beside it.

**Seen to fail:** `tools/fault.py` caught 2 of 2 faults:
- With the mixin unregistered, it failed on "a stalactite fell in zero-G: Block{minecraft:air}".
- With the fall cancelled everywhere, not only in zero-G, it failed on "a stalactite outside zero-G did not fall when its roof went".

Client look: in deep space at x 30000, y 200, z 30000, two pointed dripstones were hung under a stone roof and the roof was set to air. Three `/execute if block` reads, about 3 s apart, each said both blocks still hung, and none found a falling block near them. The photo set `build/client-shots/dripstone.png` shows the two-block stalactite hanging alone in the void from four sides.
