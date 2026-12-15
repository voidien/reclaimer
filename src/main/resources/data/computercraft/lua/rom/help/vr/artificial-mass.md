# Artificial Mass

It has mass while it has power and no redstone signal switches it off: gravity fields then pull on it, and through it on the vessel that carries it (`station/MassPull`).

- `isOnline()`: whether it has mass now
- `isPowered()`: whether a redstone signal switches it off, which a script can't override
- `getMass()`, `setMass(share)`: the mass set, kept to 0 up to 1 and to the nearest twentieth (0.333 sets 0.35), as the screen's buttons and the Control Panel's row set it; the setter returns what it set. Less mass is pulled less and uses less power
- `getPulledMass()`: the mass fields pull on now: what is set while it runs, 0 while it is dark or switched off
- `getGravity()`: the gravity where it stands now, whether it runs or not: `x`, `y`, `z` along the world's axes as shares of normal gravity, every field that reaches it added up; all 0 where none does. Its vessel is pushed by this times `getPulledMass()`
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in the buffer, and its size
- `getEnergyUse()`: Forge Energy it uses each tick it runs, for its mass as set now (config `massFeBase` plus the set share of `massFePerMass`)
