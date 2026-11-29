## zero-g-falling-entity: a block let loose by any means stays put in zero-G (2026-11-28)

The known-issues sweep (the owner, 2026-11-28: worst for a player first, one branch per issue). Zero-G held a `FallingBlock` (sand, gravel, anvils) by cancelling its tick, but a falling block entity let loose any other way still came loose: it drifted off as an entity and dropped as an item after 30 seconds. In our pack that is vanilla scaffolding with nothing to stand on (it lets itself go through `FallingBlockEntity.fall`) and a block from Create's Potato Cannon (`PlaceBlockOnGround` spawns one); any mod's own falling block too. A scan of the pack's jars found no other mod that spawns one (Create's plough only handles one it meets).

- **`HeldFalling.onEntityJoinLevel` (new).** A fresh falling block entity whose spot is zero-G and free is cancelled, and its block goes back where it starts. A waterlogged one takes back the water it left, and one carrying block entity data gets it, as a landing one does.
- **Its tick is cleared** when the block is no `FallingBlock`, since a block that falls by its own tick (scaffolding does) would come loose again at once, every tick. A `FallingBlock` keeps its tick, so `FallingBlockMixin` holds it and a Gravity Generator lit under it lets it fall as before.
- **Left as it was, and narrowed in `docs/known-issues.md`:** a block put back with its tick cleared does not fall when a Gravity Generator lights under it until something changes beside it. One read from disk, or one whose spot is taken, floats and drops as an item as before.
- **Not looked at:** how Sable treats falling block entities of its own. The auto-mode classifier refused a look at its class names (the owner's rule: no work on Sable's code). Both GameTest suites, its ships among them, pass on the branch.
- `docs/design/world-and-dust.md`: the zero-G sentence says so.
- **Test.** `SpaceGameTests.aBlockLetLooseByAnyMeansStaysInZeroG` (main): unsupported scaffolding and a block let go of through `FallingBlockEntity.fall` stay in deep space, with no falling entity left and no tick queued again; the same scaffolding in the overworld still falls.

Faults caught: 3 of 3. The put-back off ("scaffolding with nothing to stand on came loose in zero-G: Block{minecraft:air}"); its tick not cleared ("the scaffolding put back ticks again and again"); and put back without asking whether the spot is zero-G ("scaffolding with nothing to stand on did not fall in the overworld").

Not seen in a client: no text changed; the blocks and entities are read in the GameTest.

## Decisions pending (for the owner)
- None.
