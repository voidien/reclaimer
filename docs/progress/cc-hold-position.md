## CC item 2, PR G: `holdPosition` (2026-11-11)

The second autopilot PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan", "The autopilot").

- **`ship/PositionHold`**, pure: the speed a vessel should have toward a spot. Each of the ship's three axes on its own, as the dampener works: toward the spot, a block a second for each block left, never more than half the thrusters' braking on that axis could stop in the distance left, 8 blocks a second at most, nothing within a hundredth of a block. An axis without thrusters both ways is left alone (it could not get there, or could not stop there). The numbers are a `Rules` record with one `DEFAULT`.
- **`Autopilot.HoldPosition(x, y, z)`**, the third command. A command is now told an **`Autopilot.Situation`** each tick (the Helm's place in the world, the vessel's velocity and orientation, and what its thrusters can stop along each axis, each way) in place of the bare velocity: the context record the reviewer of PR F asked for. A command may now name **a velocity** as well as a facing (`Autopilot.velocity`, null by default).
- **In the Helm's tick** a command's velocity goes where a matched vessel's speed goes: the dampener stops the drift from it, and takes the last of it off exactly. The dampener is on for the tick whatever the script set (as aim steering is on for a facing). A command's velocity wins over a matched vessel's.
- **The held point is the Helm**, not the centre of mass: it is the one point of the ship a script can name. `HelmBlockEntity.worldSpot()` reads it.
- **New Lua functions:** `holdPosition()` (here), `holdPosition(x, y, z)`, `getPosition()`; `getAutopilot()` gives the spot.
- The rig's renewal at 80 ticks is the RCS lock again (on as it was), so a test's own dampener stands.

**Tests:** `PositionHoldTest` (unit, 7). `AeronauticsGameTests` (aero), on the autopilot's rig: `aScriptsHoldPositionBringsAShovedShipBack` (told to hold, then shoved north and east at 3.4 blocks a second: 150 ticks on the Helm is within half a block of its spot and the ship is still; the command and `getPosition` read back) and `aScriptsHoldPositionTakesTheShipToASpot` (a spot six blocks north and two east, the script's dampener off: there within half a block and still; two numbers and not-a-number are errors). `theHelmIsAPeripheral` lists the two functions.

**Known limits**
- One command at a time: `holdPosition` cannot be combined with `faceDirection`. The heading under it is the script's RCS lock or its own turn axes.
- A turning ship holds the Helm's place, so the ship swings about its Helm, not its centre of mass.
- An axis with thrusters one way only is not used at all, even where coasting there and braking would do.
- The hold is against the world: next to a moving station it is left behind. Holding a place against a matched vessel is PR H's and I's ground.
- The GameTests move along the rig's two axes with jets (north-south and east-west); it has none up and down.

**Still owed in the game:** a real computer calling `holdPosition()` on a ship, a push with another ship, and the ship coming back.

## Decisions pending (for the owner)
- **The hold's numbers are constants** (`PositionHold.Rules.DEFAULT`: a block a second for each block, 8 blocks a second at most, half the braking). Default taken: constants, as the other steering numbers of the Helm (`HOLD_RAMP`, `HOLD_DEADBAND`) are; say if you want any in the config.
- **`getPosition()` on the Helm** is new and was not in the plan: `holdPosition(x, y, z)` is of no use to a script that cannot read where it is, and the Station Core and Anchor already have one. Default taken: built. Say if a ship's position should cost something (a sensor block), and it comes out.

## Ideas for the owner
- **`holdPosition` with a facing**: `holdPosition(x, y, z)` and `faceDirection` together (a command for the speed and one for the heading, kept apart). Today it is one command at a time.
- **Hold against the matched vessel**: a spot in a station's frame, so a ship keeps its place beside a moving station.
- **`debug helm` naming a script's command and its spot** (with the reviewer's `debug helm` for a Helm a script flies).
