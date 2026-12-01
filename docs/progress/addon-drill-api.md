## Extension point: an addon's tool can grind rock to dust and set its own energy cost (2026-12-01)
- Answers n1201a-x-addon-drill ("Add grinding and energy cost to the tool API", as recommended).
- **API:** `api.body.ToolModuleType` has two new default methods:
  - `grindsRock()`, false by default: whether the tool grinds asteroid rock to dust as our drill and laser do.
  - `energyPerBreak(float drillEnergy)`, by default the drill's `asteroids.drillEnergy`: the energy the tool spends for each block of asteroid rock it breaks. A cost below 0, or NaN, costs nothing. Before that guard, a NaN would have become the body's energy, since `Energy.consume` skips only a cost of 0 or less.
  - These are additions, so `API_VERSION` stays 4.
- **What changed:** `Drilling` asks the tool type in place of checking for our tools by name. Our Mechanical Drill and Mining Laser now say they grind, and the laser returns its own `asteroids.laserEnergy`.
  - An addon's tool that grinds can dig asteroid rock. It grinds the rock to its dust, and ore too unless it takes ore whole.
  - Before, an addon's tool could dig rock only by taking ore whole, and it always paid the drill's energy.
- **Nothing changes in play:** the drill, the laser and the Harvester grind, take and spend as they did.
- **Left as they were (the row's advice):** salvaging, the nanite swarm and the tractor beam are still checked by name, since each is our own tool's whole behaviour. Opening those to addons is a later design step.
- **Docs:** the `tool_module_type` row in `docs/design/extension-points.md` names the two methods.
- **Tests:**
  - `AsteroidGameTests.anAddonToolGrindsRockForItsOwnEnergy` (new). The GameTest pack registers a tool, `void_reclaimer_test:grinder`, that grinds and spends 3.25 energy a block. It digs metallic rock, the player gains the drill's dust yield, and it spends its own 3.25, not the drill's.
  - `aNaNEnergyCostSpendsNothing` (new). The GameTest pack's `void_reclaimer_test:nan_grinder` returns NaN. It still grinds, and the body's energy is unchanged.
  - `drillGrindsRockToDustOfItsKind` and `harvesterLetsTheBlockDropWhole` now check that the drill and the Harvester spend exactly `asteroids.drillEnergy`. Before, they checked only for more than `drillEnergy - 0.5`, which is anything above 0 at the defaults.
  - `MiningLaserGameTests.aLaserGrindsRockSlowerThanADrillAndForMoreEnergy` already checks the laser's own energy.
- **Faults (`tools/fault.py`, all caught):**
  - `Drilling.grinds` checking for our drill and laser again fails `anAddonToolGrindsRockForItsOwnEnergy` ("can't dig").
  - `Drilling` spending the drill's energy for every tool fails it too ("spent 0.5, not its own 3.25").
  - Passing the cost unguarded fails `aNaNEnergyCostSpendsNothing` ("left the body's energy at NaN, not 100.0").
  - Halving every break's cost fails `drillGrindsRockToDustOfItsKind` and `harvesterLetsTheBlockDropWhole` ("spent 0.25, not 0.5"). The old check, more than `drillEnergy - 0.5`, passed it.
  - Checked with link-readers-tag and addon-drill-api merged in on top of main 1aacdbe17: fastTest green, and the asteroid, mining-laser and cable GameTest classes passed (38 tests).

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- (n1201d-harvester-hook) **A Harvester-style hook on `ToolModuleType`.** `Drilling.digs` still checks for `ToolModules.HARVESTER` by name, so an addon cannot make a tool that digs rock and lets it drop whole unless it takes ore whole too. A method such as `digsRockWhole()` would open that up, as `grindsRock` did for grinding.
