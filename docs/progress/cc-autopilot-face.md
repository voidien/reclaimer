## CC item 2, PR F: the autopilot's frame, `faceDirection` and `faceVelocity` (2026-11-11)

The first autopilot PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan", "The autopilot").

- **`ship/Autopilot`**, pure: a command a script gives the Helm in place of flying every axis. A sealed interface with one record a command (each is a Lua function of the Helm, so the set is closed); each tick it says where the nose should point, in the world, or nothing. `FaceDirection` (a unit vector; a way with no length or not a number is refused) and `FaceVelocity` (the way the vessel goes; under `Prograde.SHOWN_FROM`, 0.1 blocks a second, nothing).
- **In the Helm's tick** the command's way is turned into the ship's frame and handed to `AimController.Aimed` as the look, where a pilot's look goes with aim steering: the script's settings say "aim steering" only on a tick its command names a way. So the turn is the pilot's own: no faster than the vessel can stop, eased at the end, through the real thrusters and gyroscopes. A turn axis the script sets with `setInput` wins on that axis; roll is held by the script's RCS lock.
- **The command is part of the script** (`HelmBlockEntity.Script.autopilot`, not saved): it goes with the script's loss and `clearInput()`, and a pilot taking the seat or a clamp taking the vessel ends it where the script's axes are zeroed. Giving a command takes the Helm and counts for the dead man's switch; a command must be renewed like any input.
- **New Lua functions:** `faceDirection(x, y, z)`, `faceVelocity()` (both answer whether the command was kept), `getAutopilot()`, `clearAutopilot()`.
- **Not in this PR, against the plan's line for F:** the wanted velocity (it comes with `holdPosition`, PR G, its first user) and `vr_autopilot_done` (with PR H: neither of these two commands ends, so the event could not be tested here). The plan's line says so.

**Tests:** `AutopilotTest` (unit, 5: the unit vector, what is refused, prograde, nothing when going nowhere, and the aim steering turning toward a command's way with a held axis winning). `AeronauticsGameTests` (aero), on the parking hold's rig with its pilot up: `aScriptsFaceDirectionTurnsTheShip` (a ship facing north told to face east points east within a degree 150 ticks on, and is still; the command reads back; three zeros are refused; `clearAutopilot` ends it and leaves the script the Helm) and `aScriptsFaceVelocityTurnsTheShipTheWayItGoes` (shoved east with the script's dampener off it coasts and turns its nose east within a degree; a pilot takes the seat and the command is gone). `theHelmIsAPeripheral` lists the four functions.

**Known limits**
- The rig has yaw and roll jets and no pitch jets, so a way above or below the ship's level is not flown in a GameTest; the maths is the pilot's aim steering, which is.
- A way dead astern turns left about (the aim steering's rule).
- `faceVelocity` follows the velocity in the world, not the drift against a matched vessel.

**Still owed in the game:** a real computer calling each function, and a look at a ship turning to a way and following its velocity through a curve.
