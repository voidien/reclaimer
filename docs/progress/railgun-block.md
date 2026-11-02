# Cargo Railgun: the two ends and the card

- **Cargo Railgun, Railgun Catcher, Sensor Card** (`railgun/`): both ends have 27 slots and a Forge Energy buffer, with a screen on a right-click. Funnels and pipes load a railgun and empty a Catcher, and can't put anything into a Catcher. The card reads a Catcher and gives it to a railgun, in that order, and keeps it for the next railgun. No firing yet.
- **Range, decided alone:** `railgun.rangeShare` (0.9) of what a relay reaches at the same Dyson tier. A Helper Drone has no range rule, so this comes from what does reach a drone. It is a proposal the owner hasn't answered, and no real drone range is in this PR.
- **The shot and the hazard:** not built; the plan for them is in `docs/design/ships-and-stations.md`.
- **`Ships.worldCentre`:** where a block is in the world, on a ship or not. The Charging Pad now uses it too.
- **CC:** `RailgunPeripheral`, with `getLoad`, `getEnergy`, `getEnergyCapacity`, and `getRange` and `getTarget` on a railgun.
- **Placeholders:** textures `block/cargo_railgun`, `block/railgun_catcher`, `item/sensor_card`; prices and the Starship milestone.
- **Known issue:** breaking an end drops what it held on the floor, like the Probe Launcher, where it can despawn. The crate that drifts, in a later PR, is the place to fix that.
