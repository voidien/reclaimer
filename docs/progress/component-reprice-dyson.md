## Components, step 4f: the Dyson tier 2 parts take components

The tenth components PR, after step 4e. The same rule (`ComponentPrices.swap`: a component replaces dust at the dust it costs to make): the three Replicator recipes that open at `void_reclaimer:dyson_tier_2` and had no components.

| recipe | takes | dust before (M/Si/I/C) | dust now |
|---|---|---|---|
| `solar_core_mk3` | 2 power cells, 2 circuits | 180/130/80/100 | 136/98/80/80 |
| `cargo_railgun` | 2 motors, power cell, 4 plates | 160/80/40/80 | 114/68/40/70 |
| `railgun_catcher` | motor, power cell, 2 plates | 120/60/30/60 | 88/50/30/50 |

No superconductor: the safe default (only Core Mk III and the Ion Drive take one so far). Nothing saved changes: old worlds read the new recipes at once.

Left alone on purpose: recipes with Void Alloy or other inputs of their own (`launcher_coil`, `filter_cartridge`, `relic_scanner`), the Titan sections and Core Mk IV, the remote shells (priced by `ShellPrices`), and the hand-built Gravity Generator and Artificial Mass.

Tests: `ComponentPricesTest` (a table over the three, at the Dyson tier 2 milestone) and the GameTest `theDysonPartsTakeTheirComponentsAndPayTheRestInDust`.

## Decisions pending (for the owner)
- **Which Dyson parts take which kind (taken alone, `n1114l-reprice-dyson-which`):** a Mk III core is two cells and two boards; the railgun and its catcher are motors, a cell and plates. No superconductor. Reversible: change the `Take` on a line of `ModRecipeProvider` and run `runData`.
