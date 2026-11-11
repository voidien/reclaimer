## Roll speed: 180 degrees a second, and by the gyros (2026-11-11)

The owner's answer on the running decisions page (`h-roll-rate`): faster, as Space Engineers feels, and scaled by the body's gyros.

- `FlightPhysics.ROLL_SPEED` is 180 degrees a second (was 90); `FlightPhysics.rollPerTick` is the pure rule: the roll speed, and no
  faster than the body turns. A big body's turn is its turn rate (its Gyro Stabilisers) over its mass, so its gyros set its roll
  as they set its turn: a Shuttle now rolls at its full 120 (was held to 90), a Frigate at 45, a Titan at 15.
- The config key is `flight.rollSpeed` (was `rollRate`), so a config file written under the old default takes the new one.
- Space Engineers, looked up: a small grid may spin at up to 360 degrees a second and a large one at 180, reached by gyro torque
  against mass. We differ: no spin-up, so the lower number.
- Unit test `FlightPhysicsTest.aBodyRollsAtTheRollSpeedAndNoFasterThanItTurns`.

## Decisions pending (for the owner)

- **The numbers.** Default taken: 180 for bodies that turn freely; big bodies as they turn. Other choices: 360; a gyro module
  that fits a Drone or Mech (none does today); letting a big body roll faster than it turns (its boxes would lag its view).

## Known issues

- Not felt in the game yet: the roll keys want a hand on them. Fly a Drone and a Shuttle and roll.

## CC track: the owner's answers, in the plan (docs only, 2026-11-11)

`docs/design/ships-and-stations.md` now records the owner's CC answers from the running decisions page: the list's order 1 to 18, the
T14 runs the track first; both our data cores and shards and CC's treasure disks carry old scripts; a few are broken on purpose;
shipped Lua is tested by a GameTest with a real computer and by a unit test on CC's Lua VM; and what a Helm does when its flying
script stops (the dampener holds, or it coasts) is a setting on the Helm. No code.
