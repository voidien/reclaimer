## Ore veins, part 3: mining them
- Only the Mining Laser takes ore whole, as the owner chose: it drops the raw ore. The Drill and the Harvester grind ore to dust. `ToolModuleType.takesOreWhole` says so, so an addon's tool can do it too.
- Rich rock gives 5 times the dust when ground (`asteroids.richRockDust`).
- **Decided alone:** ground ore gives the same dust as plain rock, the Harvester can still take rich rock whole, and a block taken whole doesn't count toward a fracture, as the Harvester's never has.
