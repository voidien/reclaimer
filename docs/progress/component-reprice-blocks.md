## Components, step 4c: the Starship's blocks take components

The sixth of the components PRs (`docs/design/plans.md`, build order step 5), after steps 4a and 4b. The same rule (`ComponentPrices.swap`: a component replaces dust at the dust it costs to make), now on ten Replicator recipes for blocks that open at the Starship: the Terraforming Spire (2 power cells), the Chemical Thruster (2 motors, 2 plates), the Ion Thruster (a power cell, a circuit), the Helm (2 circuits), the Station Core (a power cell, 2 circuits), the Docking Clamp (a motor, 2 plates), the Asteroid Tug (2 motors, a circuit), the Relay (2 circuits, a power cell), the Probe Launcher (a power cell, 2 motors, 4 plates) and the Probe Casing (4 plates). The Ship and Shuttle sections and kits, and the machines, come in later PRs. Nothing saved changes: old worlds read the new recipes at once.

| recipe | takes | dust before (M/Si/I/C) | dust now |
|---|---|---|---|
| `terraforming_spire` | 2 power cells | 60/50/40/50 | 24/34/40/30 |
| `chemical_thruster` | 2 motors, 2 plates | 60/40/30/40 | 36/36/30/40 |
| `ion_thruster` | power cell, circuit | 50/50/40/30 | 28/34/40/20 |
| `helm` | 2 circuits | 40/30/20/50 | 32/14/20/50 |
| `station_core` | power cell, 2 circuits | 80/60/40/100 | 54/36/40/90 |
| `docking_clamp` | motor, 2 plates | 40/30/10/60 | 26/28/10/60 |
| `asteroid_tug` | 2 motors, circuit | 50/40/10/60 | 26/28/10/60 |
| `relay` | 2 circuits, power cell | 60/45/30/60 | 34/21/30/50 |
| `probe_launcher` | power cell, 2 motors, 4 plates | 200/120/60/120 | 154/108/60/110 |
| `probe_casing` | 4 plates | 30/20/0/10 | 22/20/0/10 |

No block takes a superconductor: that kind stays with Core Mk III, the Ion Drive and (later) the Ship's sections. The Helm names its key bindings in the Replicator's description (`replicatorNamingKeys`), so it keeps its text with the components taken.

Left alone on purpose: `gravity_generator` and `artificial_mass` (hand-built with Dense Core inputs, read by `GravityGeneratorRecipeTest`), `launch_controller` (built through `machineRecipe`, a later step), `filter_cartridge`, `launcher_coil` and `relic_scanner` (Void Alloy inputs), and the Dyson tier 2 parts (`cargo_railgun`, `railgun_catcher`, `solar_core_mk3`), which also take Void Alloy.

Tests: `ComponentPricesTest` (a table over the ten recipes: the takes, the dust through `swap`, a Starship milestone), and the GameTest `theStarshipsBlocksTakeTheirComponentsAndPayTheRestInDust` (the Relay and the Helm: dust, the Helm's text, a circuit short refuses with nothing taken, a full set queues). `ObtainabilityGameTests` crafts every block through its real recipe.

## Decisions pending (for the owner)
- **Which Starship blocks (taken alone, `n1114h-reprice-blocks-which`):** the ten above, by what each is, as in steps 4a and 4b: power and thrusters take cells and motors, the Helm and the Relay take circuits, the Probe Launcher and Casing and the Docking Clamp take motors and plates. Left for later: the hand-built and Void Alloy recipes above. Reversible: change the `Take` on a line of `ModRecipeProvider` and run `runData`.
