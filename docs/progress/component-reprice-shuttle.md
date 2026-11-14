# Components, step 4d (second half): the Shuttle's sections and Core Kit take components

The eighth of the components PRs (`docs/design/plans.md`, build order step 5), after the Ship's half of step 4d. The same rule (`ComponentPrices.swap`: a component replaces dust at the dust it costs to make), now on the Shuttle's eight sections and its Core Kit, which open at the Starship. The machines come in the next PR. Nothing saved changes: old worlds read the new recipes at once.

| recipe | takes | dust before (M/Si/I/C) | dust now |
|---|---|---|---|
| `shuttle_hull` | 6 plates, power cell | 100/75/50/65 | 70/67/50/55 |
| `shuttle_nose` | 2 plates, circuit | 20/15/10/14 | 12/7/10/14 |
| `shuttle_windshield` | 2 plates, circuit | 24/18/12/16 | 16/10/12/16 |
| `shuttle_dome` | circuit | 20/15/10/14 | 16/7/10/14 |
| `shuttle_ridge` | 3 plates | 16/12/8/11 | 10/12/8/11 |
| `shuttle_aft` | motor, 2 plates | 28/22/14/20 | 14/20/14/20 |
| `shuttle_strut` | 2 plates | 10/8/5/7 | 6/8/5/7 |
| `shuttle_nacelle` | motor, 2 plates | 30/22/14/20 | 16/20/14/20 |
| `shuttle_core_kit` | 10 plates, power cell, 2 circuits | 130/98/64/85 | 84/74/64/75 |

The Core Kit (hull, windshield and nose in one job) takes what its three sections take, so it stays 14 Metallic, 10 Silicate, 8 Ice and 10 Carbon cheaper than the three made singly, as before. The same split as the Ship's: structure takes plates, engines take motors, the windshield, nose and dome take circuits, and the hull a power cell. No section takes a superconductor.

Left alone: the Shuttle's remote shells, which are priced by config (`ShellPrices`).

Tests: `ComponentPricesTest` (a table over the nine recipes through the shared `assertPriced`, and the kit takes the sum of its three sections' takes and costs no more dust than they do), the GameTest `theShuttlesSectionsAndKitTakeTheirComponentsAndPayTheRestInDust` (the hull's and the kit's dust, a circuit short refuses the kit with nothing taken, a full set queues and takes exactly its components), and `StarshipGameTests` now gives the shuttle hull its components.

## Decisions pending (for the owner)
- **Which Shuttle sections take which kind (taken alone, `n1114j-reprice-shuttle-which`):** the same as the Ship's (`n1114i-reprice-ship-which`), by what each is. Reversible: change the `Take` on a line of `ModRecipeProvider` and run `runData`.
