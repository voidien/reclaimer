# Recycler

Its one slot is read and moved by CC's own inventory methods: anything goes in, and only what it refuses comes out. CC's own `pushFluid(tank)` sends its dust to another tank, one kind a call.

- `getStatus()`: `"recycling"`, `"taking_issued"` (an issued part, for no dust) or `"empty"`; why it waits: `"full"` (no room for all of the item's dust), `"no_power"`, `"redstone"`, `"switched_off"` (by `setEnabled`), `"disabled"` (in the settings); why it leaves the item: `"holds_something"`, `"no_worth"`, `"kept_out"` (by a datapack's tag), `"refused"` (by an addon), `"too_much"` (more dust than its tank holds)
- `getProgress()`: how far it is with the item it works on, 0 to 1
- `getEnergy()`, `getEnergyCapacity()`: the Forge Energy it holds and the most it can
- `getDust()`, `getDustCapacity()`: the dust in its tank, `{ [kind] = amount }`, and the most it holds of each kind
- `isEnabled()`, `setEnabled(on)`: whether it may work, and a switch for it: off, the item it works on waits; saved with the block
