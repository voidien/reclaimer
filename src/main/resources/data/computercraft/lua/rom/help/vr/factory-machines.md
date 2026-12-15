# Factory machines

- Cloud Siphon: `getDensity()`; cloud density at the siphon as of its last sample (0 outside a cloud, sampled once a second)
- : `getPower()`; shaft (and addon) power, 1 at 64 RPM
- : `getSpeed()`; shaft speed in RPM
- : `getStatus()`; what it is doing, as the word its goggles go by, as of its last tick: `"making"`, or why it makes nothing: `"no_cloud"` (outside a cloud), `"thin"` (the dust is thinner than it works in), `"full"` (its output is full) or `"no_power"`; the Holo Projector's Cloud Siphon readout says the same in a line ("Making Silicon Grit", "Waiting: output full")
- : `getEnergy()`, `getEnergyCapacity()`; Forge Energy in the buffer, and its size
- : `getItems()`; output slots: `{ [slot] = { name = "...", count = n } }` (empty slots left out)
- Electrolyzer: `getProgress()`; progress toward the next batch, 0 to 1
- : `getSpeed()`; shaft speed in RPM
- : `getTanks()`; `{ water, oxygen, hydrogen }`, each `{ name, amount, capacity }` in mB
- Spinner: `getProgress()`; progress toward the next thread, 0 to 1
- : `getSpeed()`; shaft speed in RPM
- : `getItems()`; input (slot 1) and output (slot 2)

Example:

```lua
local siphon = peripheral.find("void_reclaimer:cloud_siphon")
print(("density %.2f, %d FE"):format(siphon.getDensity(), siphon.getEnergy()))
```
