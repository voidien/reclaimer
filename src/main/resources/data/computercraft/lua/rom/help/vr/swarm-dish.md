# Swarm Dish

The swarm and the sky set what it takes; the mapping split is set at any dish, one for the whole swarm.

- `getGeneration()`: Forge Energy it took in its last tick: its share of the swarm's power while it sees the sun
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in the buffer, and its size
- `seesSun()`: whether it sees the sun, as it last looked (once a second)
- `getDishesSharing()`: how many loaded dishes that see the sun share the swarm's power now
- `getSwarmPower()`: the swarm's whole power now, in Forge Energy a tick, before it is shared
- `getMappingShare()`: the share of the live satellites that map signals instead of beaming light, 0 to 1
- `setMappingShare(share)`: sets that share for the whole swarm, 0 to 1 (anything else is an error); returns the share set
- `getSatellites()`: `{ light = n, mapping = n }`: the live satellites that beam light and those that map
