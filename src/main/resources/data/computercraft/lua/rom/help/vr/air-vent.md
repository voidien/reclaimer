# Air Vent

Found on its block entity. The air is its room's, whichever of the room's vents is asked. CC's own fluid functions (`tanks`, `pushFluid`, `pullFluid`) reach the same air, but only for a computer or modem at the vent's back, where its pipe goes.

- `getAir()`: `{room, size, full, oxygen, carbonDioxide, vents, hole}`. `room` is `"closed"`, `"open"`, `"unloaded"` (part of it isn't loaded) or `"looking"` (just placed or loaded). `size` is in blocks, `full` and the two gases in mB; `size` and `full` are 0 unless it is closed, and then the gases are only what this vent keeps. `vents` is how many share the room. `hole` is `{x, y, z}` in the world, or nil when no one place lets out; a room over 4,096 blocks big is not closed either, and may name a narrow place in it
- `getMode()`: `"fill"`, `"drain"` (both gases, oxygen first), `"drain_oxygen"` or `"drain_carbon_dioxide"`
- `setMode(mode)`: sets it, as Create's wrench does; an error for any other name
