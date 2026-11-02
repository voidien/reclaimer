## Ore Prospector, part 1: the scan
- The Ore Prospector is a sensor that finds the nearest block of each ore within 128 blocks, through any rock, once a second, and sends it to the client. The HUD and the ping come next.
- **Decided alone, against the letter of the owner's answer:** one mark for each ore, not one nearest vein in all. Void Alloy lies deep in rock whose surface is full of common ore, so the nearest of all could never be it.
- **Decided alone:** Expansion milestone and 40/30/20/30 dust for 90 s, a placeholder price; `asteroids.prospectorRange` 128; no power cost, and nothing in low power. Rich rock counts as a vein.
- **Limit:** it reads loaded chunks of the level, so a loose piece of rock that has become a ship isn't marked.
- `/void_reclaimer debug prospect` shows the marks and the time a scan took.
- **Placeholder:** `item/ore_prospector.png`.
- **Measured in a client:** about 3 ms a scan, once a second, at the centre of a giant 237 blocks wide, with `debug prospect`; about 8 ms the first time, before the code warms up.
