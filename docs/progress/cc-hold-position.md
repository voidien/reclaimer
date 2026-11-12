## CC item 2, PR G: `holdPosition` (2026-11-11)

The second autopilot PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan", "The autopilot").

- **`ship/PositionHold`**, pure: the speed a vessel should have toward a spot. Each of the ship's three axes on its own, as the dampener works: toward the spot, a block a second for each block left, never more than half the thrusters' braking on that axis could stop in the distance left, 8 blocks a second at most, nothing within a hundredth of a block. A weak axis closes more gently: for each block no more than its weaker thrust over 4 (`Rules.damping`, 4 times the dampener's ramp), so the dampener's own loop can follow and the ship does not swing past the spot. An axis without thrusters both ways is not flown (it could not get there, or could not stop there). The numbers are a `Rules` record with one `DEFAULT`.
- **`Autopilot.HoldPosition(x, y, z)`**, the third command. A command is now told an **`Autopilot.Situation`** each tick (the Helm's place in the world, the vessel's velocity and orientation, and what its thrusters can stop along each axis, each way) in place of the bare velocity: the context record the reviewer of PR F asked for. A command may now name **a velocity** as well as a facing (`Autopilot.velocity`, null by default).
- **In the Helm's tick** a command's velocity goes where a matched vessel's speed goes: the dampener stops the drift from it. **The last of a drift is taken off for nothing only on an axis where the command wants no speed** (`Autopilot.atRest`): toward a speed that is not zero the thrusters do the work and burn for it (the reviewer's blocking finding: the wanted speed changes a little each tick, and the exact snap carried the ship along with every thruster shut). The command's velocity stays a ramp under the Helm's speed cap (`Autopilot.underCap`), so the cap's brake does not fight it. The dampener is on for the tick whatever the script set (as aim steering is on for a facing). A command's velocity wins over a matched vessel's.
- **The held point is the Helm**, not the centre of mass: it is the one point of the ship a script can name. `HelmBlockEntity.worldSpot()` reads it.
- **New Lua functions:** `holdPosition()` (here), `holdPosition(x, y, z)`, `getPosition()`; `getAutopilot()` gives the spot.
- The rig's renewal at 80 ticks is the RCS lock again (on as it was), so a test's own dampener stands.

**Tests:** `PositionHoldTest` (unit, 8), `AutopilotTest` (two new: `atRest`, `underCap`). `AeronauticsGameTests` (aero), on the autopilot's rig: `aScriptsHoldPositionBringsAShovedShipBack` (told to hold, then shoved north and east at 3.4 blocks a second: 150 ticks on the Helm is within half a block of its spot and the ship is still; the command and `getPosition` read back) and `aScriptsHoldPositionTakesTheShipToASpot` (a spot six blocks north and two east, the script's dampener off: there within half a block and still, never more than a quarter block past it on the way; two numbers and not-a-number are errors). `theHelmIsAPeripheral` lists the two functions.

**Known limits**
- One command at a time: `holdPosition` cannot be combined with `faceDirection`. The heading under it is the script's RCS lock or its own turn axes.
- A turning ship holds the Helm's place, so the ship swings about its Helm, not its centre of mass.
- An axis with thrusters one way only is not used at all, even where coasting there and braking would do.
- The hold is against the world: next to a moving station it is left behind. Holding a place against a matched vessel is PR H's and I's ground.
- The GameTests move along the rig's north-south and east-west axes. Its roll jets push up and down, so the command holds that axis too, and the tests' distance counts it.
- **The Helm's point is held with the centre of mass's speed.** While the ship turns, the Helm circles its centre and the hold chases it, about the Helm's speed round the centre over the closing rate behind; it settles when the turn ends. (Reviewer's finding 4, not taken: feeding the Helm's own speed into the dampener would make a spinning ship thrust in circles.)
- The ship stops where the wanted speed falls inside the dampener's dead band (0.05 blocks a second): 5 hundredths of a block from the spot for a ship whose thrust is 4 blocks a second each second or more, further for a weaker one (0.4 blocks at a thrust of 0.5).
- The braking the approach counts on is every thruster with any push along the axis, electric ones at full with any charge: an estimate on the high side, which the half share and the gentle closing cover (reviewer's finding 6, not taken).
- `holdPosition()` with no numbers, given again, holds the new place (documented; a `keepAlive()` is an idea below).
- **No GameTest shows that the thrusters do the braking** (fuel or charge drawn): `Autopilot.atRest` is unit-tested, and its use in the tick is one line no test fails without. A closed-loop unit test is an idea below.
- Not tested: a command's velocity winning over a matched vessel's, and a `setInput` move axis under the hold.

**Still owed in the game:** a real computer calling `holdPosition()` on a ship, a push with another ship, and the ship coming back.

## Decisions pending (for the owner)
- **The hold's numbers are constants** (`PositionHold.Rules.DEFAULT`: a block a second for each block, 8 blocks a second at most, half the braking). Default taken: constants, as the other steering numbers of the Helm (`HOLD_RAMP`, `HOLD_DEADBAND`) are; say if you want any in the config.
- **`getPosition()` on the Helm** is new and was not in the plan: `holdPosition(x, y, z)` is of no use to a script that cannot read where it is, and the Station Core and Anchor already have one. Default taken: built. Say if a ship's position should cost something (a sensor block), and it comes out.

## Ideas for the owner
- **A pure closed-loop test of the Helm's holds** (the reviewer's `HelmLoopSim`): a point mass run through `PositionHold`, the dampener's loop and the take-off rule, over thrusts from 0.25 to 40, asserting no overshoot and no speed gained without thrust. It needs the tick's take-off rule pulled out into `ThrustAllocator`. The reviewer's scratch simulation found the free braking in seconds.
- **"Free speed this second" in `debug helm`**: what the Helm took off or gave outside the thrusters, beside the thruster arrows.
- **A Lua `keepAlive()`** for the dead man's switch, so a script need not renew by giving its command again or toggling a hold.
- **The matched vessel's exact snap has the same hole on a small scale**: a Helm matched to a vessel that changes speed slowly follows it for nothing inside the take-off band. It needs a second vessel to spend the fuel, so it is left as it was; say if it should go.
- **`holdPosition` with a facing**: `holdPosition(x, y, z)` and `faceDirection` together (a command for the speed and one for the heading, kept apart). Today it is one command at a time.
- **Hold against the matched vessel**: a spot in a station's frame, so a ship keeps its place beside a moving station.
- **`debug helm` naming a script's command and its spot** (with the reviewer's `debug helm` for a Helm a script flies).

**Seen to fail:** 18 of 18 faults caught (`tools/fault.py`): 9 in the two GameTests (the command's velocity not fed in, the dampener not forced on, the place, the braking read each way, the Lua forms and the read-back, an approach 20 times too eager failing the overshoot check) and 9 in the unit tests (frames, the stoppable rule, push and brake, arrival, the gentle closing, the at-rest rule, the cap).

**Reviewer (Opus, xhigh), on the committed diff.** Taken: the free braking and speeding up (finding 1: the exact snap toward a wanted speed that is not zero; now only at rest, with the gentle closing for weak axes it had hidden the need for); the speed cap (2); renewal moving the spot (3, in the docs); the origin as a fallback place (5); the two wrong sentences in the docs (7); a match not looked up under a command (8). Tests added for an overshoot, the at-rest rule, the cap and the spot being in the world. Not taken: the Helm's own speed in the dampener (4), the high braking estimate (6), `holdPosition()` answering false before the script arrives when the Helm has no place (8), and GameTests for fuel drawn, a matched vessel under a command and a move axis under the hold; each is under "Known limits".
