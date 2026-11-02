## A Create drill gets half the ore: done
- A Mechanical Drill breaking asteroid ore gets half the raw ore on average (`asteroids.machineOreShare`, 0.5), as the owner chose: it is the slow, automatic way, and the Mining Laser gets all of it. Plain rock is unchanged, and a crash keeps its full drops.
- Create breaks blocks with no player, so no `BreakEvent` fires. Its `BlockDropsEvent` does fire, but with an empty list, and the real drops go straight to the machine, so no event can change them: it takes a mixin on `BlockHelper.destroyBlockAs`, which also covers drills on contraptions.
- **Tests:** `aCreateDrillGetsAShareOfTheOre` with a real drill on a motor, `MachineDropsTest`.
