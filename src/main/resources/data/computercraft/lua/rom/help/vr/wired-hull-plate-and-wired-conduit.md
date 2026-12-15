# Wired Hull Plate and Wired Conduit

A hull plate with a wire in it, and the thin conduit that is the same wire in a pipe (it is the same block entity, so one set of functions reads both): Forge Energy put into one runs on through the wired blocks it touches and into any lamp, Relay or battery that touches them. It carries power and never drains a machine.

- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in the buffer, and its size
- `getEnergyPerStep()`: the most it hands on to each touching block in one step (4 ticks)
