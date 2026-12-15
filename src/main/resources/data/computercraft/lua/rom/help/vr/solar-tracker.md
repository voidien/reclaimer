# Solar Tracker

Both tiers, the Solar Tracker and the Solar Tracker Mk II. Read-only: sunlight sets what it gives.

- `getSpeed()`: the speed it turns the network at (RPM), 0 in the dark
- `getStressCapacity()`: the stress capacity it adds, in SU
- `getSunlight()`: the effective sky light it turns by, 0 to 15; deep space's sun is 10, full output
- `getOutputShare()`: the share of its full output the light gives, 0 to 1
