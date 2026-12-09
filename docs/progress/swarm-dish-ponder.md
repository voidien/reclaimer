## Machines: a Ponder scene for the Swarm Dish (2026-12-09, swarm-dish-ponder)

From the Dyson plan (`swarm-plan.json`, `swarm-dish-ponder`).
- Scene `swarm_dish`, "Taking Power from the Dyson Swarm" (`MachineScenes.swarmDish`, on the Swarm Dish in `VoidReclaimerPonderPlugin`): the dish takes the light satellites' power while it sees the sun; it feeds a touching Charging Pad and cables can pull; a block shown over it puts it in the dark; loaded dishes in the sun share evenly, more with more light satellites and a higher tier; a computer at any dish sets the swarm's mapping split; a right-click reads it.
- Structure `ponder/swarm_dish.nbt` from `tools/ponder_structures.py`: the dish, a Charging Pad to its east, a smooth stone two above it.
- `docs/ponder-catalog.md`: its row; it leaves "A scene to come".
- The words state only what the code does (`SwarmDishBlockEntity`, `SwarmDishes`, `SwarmDishPeripheral.setMappingShare`); amounts are config, so none is named. Wording decided alone, as the house rule allows (no row: a scene's words follow the block's own tooltip).
- Tests: `PonderCatalogTest` (the scene and structure are listed).
- Client look: 2026-12-09 in the test client (`quick.sh ponder swarm_dish 4 12`): all six lines show in full beside the dish, the block above it comes for the dark line and goes, the Charging Pad touches it to the east; nothing clipped or overlapping (row `n1209m-swarm-dish-ponder-ship`, the owner's "Ship it after a client look").

## Decisions pending (for the owner)
- None.
