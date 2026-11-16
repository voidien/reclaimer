## 2026-11-16: Offroad's wheels drive a rover on Earth, and a rover exhibit (n1116r-rover-walker)
The owner's go of 2026-11-16 ("Build both now, placing the blocks by id and reading none of their code"): Offroad, Aeronautics and Simulated belong to the Simulated Project, whose AGENTS.md declines AI work on its code, so their blocks are placed by id and their items used as a player does; only their data files (block states, lang) were read, never a class.

What was learned by trial alone: `offroad:wheel_mount` is a Create kinetic block taking rotation through its back (about 16 stress units per RPM); a Tire goes on with a right-click on the mount's front holding `offroad:tire`, and is kept in the mount's saved data as `CurrentStack`. Mounts on the two sides of a rover face away from each other, so both axles must turn the same way in the world: a motor per side at the same speed turned the rover on the spot. At 64 RPM it rolled 23 blocks in two seconds, off its floor.

- **Test:** `RuinedEarthShipGameTests.aRoverDrivesOnEarth` (aero suite, at 124,000 / 200 / 3,000 on Earth): the showcase rover's blocks on a stone floor, tires put on by a test player's clicks, its one motor at 8 RPM, assembled by `sable assemble connected`. It must roll at least 2 blocks along its wheels in the sample, stray under half a block across them and stay on the floor. Seen to fail with the motor at 0 (rolled 0.36 blocks; `tools/fault.py`). The one motor and its cogwheel row drive it straight.
- **Exhibit:** `earth_rover` (slot 5 of the Earth wing, `debug/showcase/earth/RoverExhibit`, `docs/showcase/earth.md`), in sector 10 north of the airship: four Wheel Mounts with a Tire each, both axles turned by one creative motor through a row of three cogwheels (the end cogs turn the same way), under a deck of andesite casing; assembled by Sable and standing on its wheels, the motor stopped. Its chest has the small, large and monstrous tires, redstone torches and levers (redstone on a mount's side steers, on its top brakes, by Offroad's block states). Test: `ShowcaseEarthAeroGameTests.showcaseEarthRover`, built twice, one ship, in its own batch; seen to fail with the tires left off ("4 wheel mounts, 0 with a tire").
- **Not here:** recipes and prices for Offroad's parts, which are the T14's.

`docs/design/plans.md` ("Rover", "A walker ship exhibit", the fill-ins) says so.

## Decisions pending (for the owner)
- **The walker exhibit is skipped** (Running page row `n1116r-walker-skip`). Aeronautics, Simulated and Offroad have no leg or walker block to place by id; the nearest is Simulated's steering wheel. Default: not built; it is built when one of those mods, or another Create addon the owner picks, adds a walker block.

## Ideas for the owner
- **The Helm could drive a rover:** its throttle setting a rotation speed (a Create Speed Controller, or our own motor block) rather than thrust, so the same seat flies an airship and drives a rover on Earth. A design call first, as it touches the Helm.
