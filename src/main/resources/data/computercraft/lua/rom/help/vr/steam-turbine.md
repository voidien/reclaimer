# Steam Turbine

Read-only: ice and fuel go in through funnels and hoppers.

- `isRunning()`: whether it is boiling, and so turning, now
- `getSpeed()`, `getStressCapacity()`: the speed it turns the network at (RPM) and the stress it adds (SU), 0 while it stands still
- `getWater()`, `getWaterCapacity()`: water in its tank and the tank's size, in mB
- `getIce()`, `getFuel()`: ice items waiting to melt, and pieces of fuel waiting
- `getBurnTicks()`: ticks left on the piece of fuel burning now
