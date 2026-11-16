## 2026-11-16: a Create part in a Motor is worth 2 Metallic
The owner answered the Running page's row `n1115d-motor-alloy-worth` ("A Create part in a Motor is worth 1 Metallic") with "2 Metallic", over my recommendation of keeping 1. Built as the answer.

- **The Fabricator's Motor** (`ModRecipeProvider.components`): 4 Metallic and 2 Silicate, down from 5 and 2 (6 and 2 before the owner's answer of 2026-11-15). Its inputs are unchanged: 2 plates, 2 copper ingots, a redstone and a Shaft or an Andesite Alloy.
- **What a Motor stands for** (`ComponentPrices.EQUIVALENT`): 8 Metallic and 2 Silicate (2 plates and the Motor's own dust), down from 9 and 2. So a Replicator recipe that takes a motor and also has the dust-only price pays 1 Metallic more dust for the component price than at 5 (for each motor it takes: every recipe that takes one, and 2 more for the six that take two motors: the Chemical Thruster, Asteroid Tug, Cargo Railgun, Probe Launcher, the Ship's Mk II engine nacelle and the Gyro Stabiliser). The dust-only price is unchanged (`dust_only` is the old price), so a body without motors pays what it always paid.
- **Tests:** `ComponentPricesTest` (the swap, the Mech Torso, the Ion Drive and the Solar Tracker Mk II; the tables of Starship, Ship, Shuttle, machine and Dyson recipes take their expected dust from `swap`, so they follow) and `ComponentGameTests` (torso 24 Metallic, kit 32, Ion Drive 36, Solar Tracker Mk II 28, Railgun Catcher 90). `ComponentPricesTest.theEquivalentsAgreeWithTheFabricatorsRecipes` holds the equivalent to the Fabricator's own recipe, so the two cannot drift.
- **Docs:** `docs/design/machines-and-materials.md` (the Motor's price and its history), `docs/recipes.md` and `docs/reachability.md` regenerated (`tools/progression.py`).

## Known issues
- A config or datapack that wrote its own Motor price keeps it: only the built-in recipe moved.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
