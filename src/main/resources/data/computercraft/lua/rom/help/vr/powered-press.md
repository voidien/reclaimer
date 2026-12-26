# Powered Press

Its items are read and moved by CC's own inventory methods: slots 1 to 4 are its pads, 5 to 12 what it made.

- `getStatus()`: `"pressing"`, `"empty"` (nothing on its pads that it can press), or why it waits: `"full"`, `"no_power"`, `"no_dust"`, `"redstone"`, `"switched_off"` (by `setEnabled`), `"disabled"` (in the settings)
- `getProgress()`: how far through its stroke it is, 0 to 1
- `getEnergy()`, `getEnergyCapacity()`: the Forge Energy it holds and the most it can
- `getDust()`, `getDustCapacity()`: the dust in its own tank, `{ [kind] = amount }`, and the most it holds; it draws more from a Dust Tank touching it as it runs short
- `isEnabled()`, `setEnabled(on)`: whether it may work, and a switch for it: off, a stroke waits where it is; saved with the block
