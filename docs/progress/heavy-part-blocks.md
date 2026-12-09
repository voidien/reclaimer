## Relics: the heavy parts, engine assembly, reactor housing and cargo crane (2026-12-08, heavy-part-blocks)

- Three plain blocks, `engine_assembly`, `reactor_housing` and `cargo_crane` (the owner's answer, row n1207c-heavy-what), as hard as obsidian (50, blast 1200), in `#void_reclaimer:heavy_salvage`: only the Heavy Salvage Tool breaks one. No block entity, no state: no CC peripheral, and no line under "Blocks with no peripheral" (that list is of block entities).
- Cut free, each drops what it held where it stood and nothing of itself (rows n1207c-heavy-gives and n1207c-heavy-carry), by its block loot table: the engine 2 to 3 power cells and a 25% chance of a superconductor; the reactor 1 to 2 superconductors and a 50% power cell; the crane 2 to 4 motors and a 50% power cell; each a 10% chance of an artifact part, rolled as a medium wreck's (`roll_artifact`). Placeholder amounts.
- No recipe: they are found, not made (heavy-parts-in-wrecks puts them in ship wrecks). Block items in the creative tab beside the relic blocks.
- Tests: `HeavyPartGameTests.onlyTheHeavyCutterFreesAHeavyPartAndItsGoodsDropWhereItStood` (each of the three: the Salvage Tool can't break it; the Heavy Salvage Tool cuts it free; its main component lies within a block of where it stood; it never drops itself).
- Seen to fail: NOT YET RUN (the heavy queue ran out at the stretch's end; runData has not run on this branch either). The planned faults, on the generated data: the engine assembly taken out of `#void_reclaimer:heavy_salvage`, and the cargo crane's motors swapped for stone in its loot table.
- Docs: `docs/design/relics.md` ("Heavy parts").
- Placeholder art: `textures/block/engine_assembly.png`, `reactor_housing.png`, `cargo_crane.png` (16 x 16, drawn by script), rows in `tools/art/asset_list.py`.
- Not seen in a client: three block names and their placeholder textures; owed to the stretch's batch client look.
- Old wording: none.
- Known issues: none checked beyond the player's break: a Create drill or a deployer may still break a heavy part (not tried); a blast of 1200 resistance stops vanilla explosions.

## Decisions pending
- n1208j-heavy-part-loot (open): what each heavy part gives. Default taken (placeholders): engine 2-3 power cells and 25% superconductor; reactor 1-2 superconductors and 50% power cell; crane 2-4 motors and 50% power cell; 10% artifact part each (a medium wreck's roll). Options: keep; fewer (1 of the main component); more, scaled by wreck size.
- n1208j-da-heavy-hardness (decided alone): heavy parts are as hard as obsidian (50, blast 1200); why: with the cutter's speed 20 a cut takes about 3.75 seconds, and explosions leave them.
