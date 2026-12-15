# Solar Panel

Read-only: sunlight sets what it makes.

- `getGeneration()`: Forge Energy it makes each tick in the light it has now
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in the buffer, and its size
- `getSunlight()`: the effective sky light it makes energy by, 0 to 15; deep space's sun is 10, full output
- `getFacing()`: how much its top faces the sky, 0 to 1: 1 off a ship, less as its ship turns away
- `getOutputShare()`: the share of its full output the light gives, 0 to 1
