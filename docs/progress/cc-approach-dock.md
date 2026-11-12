## CC item 2, PR I: `approachDock` (2026-11-12)

The last autopilot PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan", "The autopilot").

- **`Autopilot.ApproachDock`**, the fifth command: fly in to the nearest free Docking Clamp in range until it takes the vessel. It names all three things a command can: a facing (the nose laid level in the station's frame and snapped to the nearest of its four ways), a wanted up (the station's; new, `Autopilot.level`) and a velocity (toward a spot off the clamp's face, plus the face's own velocity, so a moving station is followed).
- **`Autopilot.Dock`**, in `Autopilot.Situation`: the clamp as the ship sees it, in the world's frame (the way from the hull's nearest point to the clamp's face, the face's normal and velocity, the station's turn, the ship's nose, whether the clamp is ready, whether it turned the ship away). `DockingApproach.dock` builds it from the same look `getApproach()` reads.
- **Where the hull goes.** While the clamp is ready (powered, its face clear, yaw and level inside its 10 degrees) the hull is sent half a block past the clamp's face, so a hull block fills the cell in front of it and the clamp's own look takes the vessel. While it is not ready, the ship waits three blocks out along the face's normal: it turns there, so the clamp never sees a ship it would refuse as misaligned, and it does not press on a clamp nobody powered. Waiting never ends the command.
- **The closing speed** is `PositionHold.wanted`, as `holdPosition`'s is: it falls with the distance and is never more than the thrusters can stop from.
- **The roll.** `AimController.Request` gained a wanted up (`level`); `Aimed` rolls toward it when no roll key is held. Only this command names one.
- **The ends.** `out_of_range` with no free clamp in range any more, `refused` when the clamp turned the ship away, both from the Helm's tick as `matchVelocity`'s end is. **`docked` comes from `ship/DockingAutopilots`**: a dock moves the Helm and its computer into the station's plot and the script is lost with it, so the Helm notes each tick that it flies an approach, and on `ShipDockedEvent` for that vessel (within two ticks) `HelmAutopilotEndedEvent` is posted with the Helm's block and the vessel's id as they were before the dock.
- **The reasons' words are in the API:** `HelmAutopilotEndedEvent.DOCKED`, `REFUSED`.
- **New Lua function:** `approachDock()`. False with no free clamp in `dockingRange` (a command the script had before stands), on no ship, and when a command is not kept.
- `docs/CC_PERIPHERALS.md` has the function's row and the event's reasons; `docs/design/extension-points.md` the event's row and `approachDock` in the `Autopilot` line of "Fixed sets".

**Tests:** `AutopilotTest` (unit, four: the facing and the level, closing and waiting, the ends, the aim steering's roll). `AeronauticsGameTests` (aero), on the autopilot's rig with a one-clamp station north of it, the ship set 2 blocks aside and yawed 20 degrees: `aScriptsApproachDockFliesInUntilTheClampTakesTheShip` (the clamp powered: the clamp takes the ship and the game bus hears `approachDock docked` once) and `aScriptsApproachDockWaitsOffAClampThatWouldNotTakeIt` (not powered: the ship lines up and waits off the face, the command stands, nothing is told). `theHelmIsAPeripheral` lists the function.

**Seen to fail:** 15 of 15 faults caught (`tools/fault.py`): the facing, the level, the seat and the stand-off, the ends and the aim's roll (unit); on the real ship, a command that only ever stands off never docks, one that only ever closes does not wait, one that does not turn stays 20 degrees off and neither waits lined up nor docks, the `docked` end not posted, the Helm not saying it flies in, no refusal with no clamp in range, the dock not reaching the command, and the command's velocity not reaching the tick.

**Known limits**
- **The hull's nearest point is the plot's bounding box**, not its real blocks: an L-shaped ship, or one whose bow is not the box's face, may never put a block in the clamp's cell. It then waits pressed toward the face until the script gives up.
- **A straight line in.** Nothing steers round the station or anything else on the way; the script must start on the clamp's side.
- **The Helm's dampener drives the centre of mass**, not the hull's nearest point, so a turning ship's hull point swings while it closes; the wait three blocks out is what keeps that harmless.
- **The docked vessel's own computer never hears `vr_autopilot_done "docked"`**: it moved with the Helm, and the event names the Helm's old block. A script reads `isDocked()` after the dock. A listener on the game bus (an addon, KubeJS) does hear it.
- `DockingAutopilots` is a map in memory, as the plan's commands are never saved: a server stopped in the two ticks between the last approach tick and the dock tells nothing.
- No GameTest for the `refused` and `out_of_range` ends on a real ship (unit only), nor for a moving station.

**Still owed in the game:** a real computer calling `approachDock()` and the clamp taking the ship; the same at a station that drifts.

## Decisions pending (for the owner)
- **The stand-off (3 blocks) and the seat (half a block past the face) are constants**, not config. Default taken: constants in `Autopilot.ApproachDock`, since neither is a balance number. Say if a server should set them.
- **At a clamp that is not ready the command waits; it does not end.** Default taken: wait (a script that powers the clamp later, or whose ship is still turning, needs no retry loop; the dead man's switch still ends a script that went quiet). Say if it should end `refused` or a new `not_ready` after a time.
- **`docked` is told with the Helm's old block and the vessel's old id**, and not to the docked computer. Default taken: as built, since neither exists after the dock. Say if the bridge should find the Helm's new block in the station and tell its computer there.

## Ideas for the owner
- **`approachDock(name)`**: a clamp by its station's name, not only the nearest free one.
- **The hull's real nearest block** in `DockingApproach` (for the pilot's HUD and the script alike), so odd-shaped ships dock.
- **Tell the docked computer** (`vr_autopilot_done "docked"` or a `vr_docked` at the Helm's new block): a script could then go on after its own dock without polling.
- **`debug helm` for scripts** (asked before): for this command it would show the dock's distance, yaw, level, ready and refusal each tick; the GameTest's failure message carries those today.
- **A way round**: a waypoint off the clamp's face before the approach (the stand-off spot first, from any side), so a script need not start in front of the clamp.
