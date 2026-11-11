## Compact Gyro: a utility module that speeds a Drone's or Mech's roll (2026-11-11)

The owner's answer on the running decisions page (third round, row `n1111c-roll`): "A gyro module for the Drone and Mech too (new part)".

- **Item `compact_gyro`, "Compact Gyro":** a utility module, tier 1, mass 0.15, no minimum size, `Stabiliser(turn_rate 0.05, roll_speed 90)`. Replicator recipe beside the Mag Boots.
- **`roll_speed`** is a new optional field of the module component's `stabiliser` spec (default 0, so every existing module and datapack reads as before). `BodyStats.rollBoost` sums it over the worn modules, fading with the wear of each one's section, as `turn_rate` does.
- **Roll:** `FlightPhysics.rollPerTick(rollSpeed, rollBoost, turnPerTick)` is `min(min(rollSpeed + rollBoost, 2 x rollSpeed) / 20, turnPerTick)`. A Drone or Mech with one gyro rolls at 270 degrees a second instead of 180. A big body still rolls no faster than it turns, so there only the gyro's small turn rate counts.
- A new field rather than `turn_rate`: the Rotor Arm already has a turn rate, so reusing it would have changed every Drone's roll.
- The roll runs on the client and is neither saved nor synced (the server checks only speed), so there is no server check to change.
- The tooltip says "Roll +90° a second on a Drone or Mech" under the turn-rate line.
- Datagen put it in the `artifact_bases` item tag by itself, as every module is.
- Tests: `FlightPhysicsTest.rollGyrosSpeedASmallBodysRollUpToTwiceTheRollSpeed`, GameTest `aCompactGyroRollsASmallBodyFaster` (a Drone and a Mech take it, the boost is 90, the roll is half as fast again, a worn section gives less). Fault checks: dropping the boost from `rollPerTick`, and dropping the `rollBoost` sum from `BodyStats`.

**Placeholder art:** `textures/item/compact_gyro.png` is a copy of the Gyro Stabiliser's icon; it has no body model (listed under "Missing module models").

## Decisions pending (for the owner)
- **The Compact Gyro's numbers, all taken alone:** name "Compact Gyro"; +90 degrees a second (270 with one; a Drone or Mech has one utility mount); the cap at twice the roll speed; mass 0.15; price 30 / 25 / 0 / 10 dust and 60 ticks; unlocked at First Structure; it fits big bodies too, where it adds a turn rate of 0.05 (a quarter of a Gyro Stabiliser). Default until answered: as built.

## Known issues
- Not seen in the client: the tooltip line and the feel of a 270 degree roll.
