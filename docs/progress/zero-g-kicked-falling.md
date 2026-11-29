## zero-g-kicked-falling: a block let loose aboard a ship in zero-G goes back on the ship (2026-11-28)

A follow-up to `zero-g-falling-entity` (81b903ee8), from the owner's ask of 2026-11-28 to check Sable's falling-block mixin against that fix. Read as class and method names with `javap` (the owner's new standing rule, in `CLAUDE.md` in this PR):
- Sable's `FallingBlockEntityMixin` hooks `FallingBlockEntity.tick` (at its `onGround()` call) to land a falling block in the plot of the ship it rides. `HeldFalling` cancels the entity before its first tick, so the two never meet.
- Sable's `entity_kicking.ServerLevelMixin` does meet it. At the head of `ServerLevel.addFreshEntity` it moves every new entity whose type is not in `sable:retain_in_sub_level` out of a ship's plot into the world (`EntitySubLevelUtil.kickEntity`: the entity's middle placed by the ship's pose, its feet that far below). `minecraft:falling_block` is not in the tag, so a block let loose aboard a ship (scaffolding with nothing under it, a Potato Cannon's shot) reached `HeldFalling` already in the world, and was put back as a world block where the hull is.

- **`HeldFalling.spot` (new).** A falling block entity whose place is inside a ship's box is mapped back into that ship's plot the way Sable moved it out (by its middle), and put back there when that spot is free and within a block of the ship's own block bounds (the block has left its cell by then, and a deck one block deep loses that layer from its bounds: the test's first run went red on exactly that); otherwise its own block, as before.
- **Test.** `SpaceGameTests.aBlockLetLooseAboardAShipStaysOnTheShip`: a block let go of through `FallingBlockEntity.fall` on a deck turned 30 and 20 degrees is on the deck again five ticks later, with no stone in the world at its place and no falling block entity left.
- **Docs.** `docs/design/world-and-dust.md` (the zero-G sentence). `CLAUDE.md`, the owner's standing rules: reading other mods' code is fine, Sable's included (class and method names, javap, a published sources jar), never copying it and never editing their files; a read the classifier blocks stops and becomes a page row.

Faults caught: 2 of 2: `HeldFalling.onEntityJoinLevel` taking the entity's own block instead of `spot` (the block went back into the world, stone where the hull is), and `spot`'s bounds without the block more on each side (the same, as the deck one block deep loses its layer from its bounds).

## Decisions pending (for the owner)
- None.
