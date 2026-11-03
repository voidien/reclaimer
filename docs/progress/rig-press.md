## Rigs, and the press rig
- `gametest/Rigs` places a Ponder structure in deep space and drives it with a real creative motor, so one file serves a test and a scene. `Rigs.runAll` runs every recipe of a kind on it and reports every failure at once.
- `PressRigGameTests`: all 7 pressing recipes run on a real Mechanical Press over a Depot. Stopping the motor fails all 7.

## Ideas for the owner
- **A press eats two key materials:** on a Depot, Carbon Paste doesn't stop at Carbon Composite Plate, it goes on to an Andesite Propeller, and a Refined Metal Nodule goes past Micro-Alloy Sheet to a Steam Vent. The press runs again on whatever it just made, and those two routes were added for Earth flight. Moving the two routes to compacting in a Basin would stop it.
