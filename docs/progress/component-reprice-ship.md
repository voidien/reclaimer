## Components, step 4d: the Ship's sections and Core Kit take components

The seventh of the components PRs (`docs/design/plans.md`, build order step 5), after steps 4a to 4c. The same rule (`ComponentPrices.swap`: a component replaces dust at the dust it costs to make), now on the Ship's fourteen sections and its Core Kit, all of which open at the Starship. The Shuttle's sections and kit follow in the next PR, then the machines. Nothing saved changes: old worlds read the new recipes at once.

| recipe | takes | dust before (M/Si/I/C) | dust now |
|---|---|---|---|
| `ship_keel` | 8 plates, power cell | 120/90/60/80 | 86/82/60/70 |
| `ship_bow` | 2 plates, circuit | 24/18/12/16 | 16/10/12/16 |
| `ship_bridge` | 2 circuits | 30/22/14/20 | 22/6/14/20 |
| `ship_hull_segment` | 4 plates | 20/16/10/14 | 12/16/10/14 |
| `ship_hull_segment_mk2` | 6 plates, power cell | 50/40/25/35 | 20/32/25/25 |
| `ship_wing` | 3 plates | 18/14/8/12 | 12/14/8/12 |
| `ship_engine_nacelle` | motor, 2 plates | 30/20/10/24 | 16/18/10/24 |
| `ship_engine_nacelle_mk2` | 2 motors, power cell | 70/50/30/60 | 32/38/30/50 |
| `ship_hardpoint` | 2 plates | 12/8/6/10 | 8/8/6/10 |
| `ship_cargo_bay` | 2 plates, circuit | 24/20/10/14 | 16/12/10/14 |
| `ship_sensor_mast` | circuit | 14/10/8/12 | 10/2/8/12 |
| `ship_rcs_cluster` | motor | 14/10/8/12 | 4/8/8/12 |
| `ship_dorsal_spine` | 6 plates | 28/22/12/18 | 16/22/12/18 |
| `ship_ventral_fin` | 3 plates | 16/12/8/10 | 10/12/8/10 |
| `ship_core_kit` | 10 plates, power cell, 3 circuits | 150/114/74/102 | 100/82/74/92 |

The Core Kit (keel, bridge and bow in one job) takes what its three sections take, so it stays 24 Metallic, 16 Silicate, 12 Ice and 14 Carbon cheaper than the three made singly, as before. Hulls, wings, fins and spines take plates; nacelles and RCS take motors; the bridge, bow, bay and mast take circuits; the keel, the Mk II hull and the Mk II nacelle take a power cell. No section takes a superconductor.

Left alone: Core Mk III (4b), `core_mk4` and the Titan's sections (Void Alloy), the Solar Cores (a later PR) and the remote shells, which are priced by config.

Tests: `ComponentPricesTest` (a table over the fifteen recipes through the shared `assertPriced`: takes, dust through `swap`, a Starship milestone; and the kit takes the sum of its three sections' takes and costs no more dust than they do), the GameTest `theShipsSectionsAndKitTakeTheirComponentsAndPayTheRestInDust` (the keel's and the kit's dust, a plate short refuses the kit with nothing taken, a full set queues and takes exactly its components), and `StarshipGameTests` now gives the keel and the kit their components.

## Decisions pending (for the owner)
- **Which Ship sections take which kind (taken alone, `n1114i-reprice-ship-which`):** by what each is, as in steps 4a to 4c: structure takes plates, engines take motors, the bridge and sensors take circuits, and the three big pieces (keel, Mk II hull, Mk II nacelle) a power cell. Reversible: change the `Take` on a line of `ModRecipeProvider` and run `runData`.
