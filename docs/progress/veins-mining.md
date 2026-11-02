## Ore veins, part 3: mining them
- Only the Mining Laser takes ore whole, as the owner chose: it drops the raw ore. The Drill and the Harvester grind ore to dust. `ToolModuleType.takesOreWhole` says so, so an addon's tool can do it too.
- Rich rock gives 5 times the dust when ground (`asteroids.richRockDust`).
- A mining Helper Drone leaves ore alone. It took blocks as items, so it would have carried ore off whole and let a Laser take raw ore from a placed block. It still takes rich rock whole, as the Harvester does.
- A block a pack tags `asteroid_ores` breaks with no drop under any other tool even if it isn't our rock, and gives no dust.
- **Decided alone:** ground ore gives the same dust as plain rock, a block taken whole doesn't count toward a fracture, as the Harvester's never has, and a crash can still knock raw ore loose.
- **Open, the owner's call:** Create's Mechanical Drill passes no player, so it fires no break event and takes ore whole.
