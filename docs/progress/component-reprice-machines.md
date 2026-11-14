# Components, step 4e: the machines at Expansion and Starship take components

The ninth of the components PRs (`docs/design/plans.md`, build order step 5), after step 4d. The same rule (`ComponentPrices.swap`: a component replaces dust at the dust it costs to make), now on the machine blocks that open at Expansion or Starship and had no components yet: the Charging Pad, Solar Core Mk II, the Launch Controller, and (a Fabricator recipe) the Solar Tracker Mk II. Nothing saved changes: old worlds read the new recipes at once.

| recipe | takes | dust before (M/Si/I/C) | dust now |
|---|---|---|---|
| `charging_pad` (Expansion) | circuit | 15/10/5/15 | 11/2/5/15 |
| `solar_core_mk2` (Expansion) | power cell, circuit | 60/45/20/30 | 38/29/20/20 |
| `launch_controller` (Starship, `massDriver` toggle) | 2 circuits, power cell | 90/65/20/70 | 64/41/20/60 |
| `fabricator/solar_tracker_mk2` (a Solar Sail gates it) | motor, circuit | 40/60/0/20 | 26/50/0/20 |

The Solar Tracker Mk II is the Fabricator's own recipe, not a Replicator's: its components come after its tracker, sail and andesite alloy (new `ModRecipeProvider.fabricating(..., base, Take, ...)`, which keeps the recipe's lack of a milestone). The Launch Controller keeps its `massDriver` config toggle (new `machineRecipe(..., base, Take, toggle, milestone)`).

Left alone on purpose: every machine at Diversified or earlier (Electrolyzer, Cloud Siphon, Spinner, Holo Projector, Sky Sensor, Cloud Collector, Heater, Fabricator and the rest), by the first-hour rule that nothing before Expansion takes a component (`ComponentPricesTest`), and the Fabricator's recipes open from First Dust (Solar Tracker, Solar Panel, Steam Turbine, Electron Tube, Crushing Wheel) for the same reason. Also left: the cheap blocks (Iris Hatch, Portal Frame and Igniter), the old parts (Runaway Thruster and the rest, each behind its own milestone), and the Dyson tier 2 parts, which are the next PR.

Tests: `ComponentPricesTest` (a table over the three Replicator recipes, with their own milestones; and the Mk II tracker's JSON: its items first, then a motor and a circuit, the dust, no milestone) and the GameTest `theMachinesTakeTheirComponentsAndPayTheRestInDust` (the Launch Controller: dust, a circuit short refuses with nothing taken, a full set queues; the Mk II tracker's recipe takes a motor and a circuit on top of its tracker).

## Decisions pending (for the owner)
- **Which machines (taken alone, `n1114k-reprice-machines-which`):** the four above, by what each is: a pad and a controller are circuit boards, a Mk II core is a power cell and a board, a Mk II tracker adds a motor and a board. Left for later or never: everything at Diversified or earlier (the first-hour rule, the owner's call to change), and the cheap blocks. Reversible: change the `Take` on a line of `ModRecipeProvider` and run `runData`.
