## Ore veins, part 2: the veins generate
- New chunks of deep space now have veins. `AsteroidVeins` works out from the body alone which vein a block belongs to, so the Prospector will be able to find one without loading a chunk.
- A vein's `share` is a measured amount of the rock: noise bunches round the middle, so the threshold comes from a table measured for this noise.
- Chunks already generated keep their plain rock.
