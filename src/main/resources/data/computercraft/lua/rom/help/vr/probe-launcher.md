# Probe Launcher

- `getRange()`: how far it fires now, in blocks
- `getCoils()`: how many coils are fitted
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in the buffer, and its size
- `getTarget()`: where it is aimed, as `x`, `y` and `z`, or nothing
- `setTarget(x, y, z)`: aims it
- `isBlind()`, `setBlind(on)`: whether it ignores its target and fires as far as it can the way it faces
- `getHeading()`: which way it faces: `compass` from 0 for north clockwise, and `elevation`, in degrees
- `canFire()`: `true`, or `false` and why not: `no_payload`, `no_casing`, `no_target`, `out_of_range`, `no_rotation`, `no_energy` or `no_owner` (a shell, and nobody has placed or opened the launcher)
- `fire()`: fires: `true`, or `false` and why not, which can also be `refused`
- `listen()`, `stopListening()`: starts and ends this computer's events from it (see "Events" at the top)

Events, after `listen()`:

- `vr_probe_fired`: the target's `x`, `y` and `z`; the payload as `{name, count}`; it fires. A shot that was stopped or `refused` sends nothing
