## Gravity Generator: a box field costs straight by its volume (2026-11-10)
The owner's answer on the page "Next Phase Calls 11-10d" (`volume`: straight by volume, big rooms far dearer).

- **Finished:** `GravityField.fePerTickBox` charges the volume over sixteen where it charged the volume to the two-thirds power over four. A 4-wide cube still costs what the sphere of its width does and a room 4 high costs what its floor's area did; every doubling of a side doubles the cost. A 16 x 4 x 16 deck: 6.4 FE a tick over the base (it was 2.5). A 32 x 8 x 32 hall: 51.2 (it was 10.2).
- **Tests:** `GravityFieldTest.aBoxCostsByItsVolume`, new numbers.

## Decisions pending (for the owner)
- **The box cost's level point is 4 blocks** (`GravityField.BOX_LEVEL`): the size at which a box costs what it did before. Bigger makes every large room cheaper, smaller dearer. Default: 4, a constant; say if you want it in the config.
