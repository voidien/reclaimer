# Coding a ship with CC: Tweaked

A tutorial for flying, docking and jumping a vessel from a computer. It is checked against the code: every function and event it names
exists, or `tools/test_cc_wiki.py` fails (`python3 tools/cc_wiki.py --check`). Each block's full table is in `docs/CC_PERIPHERALS.md`;
the wiki page `python3 tools/cc_wiki.py --html OUT` puts this guide, that reference and an index of every function in one place.

## The rules a computer follows

- **Same rules as a player.** A computer can do what a player could do by hand, with redstone or at the block's screen, and no more. The
  Helm flies through its own steering, the real thrusters, their fuel and the speed cap, so a script never pushes harder than a pilot.
- **The player wins.** While someone sits at the Helm, a script's input is not used and not kept; the same holds while a Docking Clamp holds
  the vessel. `hasControl()` says whether this computer flies the vessel now. Set your input again after `vr_pilot_left` or `vr_undocked`.
- **Main thread.** Almost every function runs on the server's thread (`mainThread = true`), so it sees the block as it is now, and each call
  waits for the server's next tick (a twentieth of a second). Only a few answer at once: `listen()`, `stopListening()`, the Relay's modem
  functions and a few fixed numbers such as `getRange()` and `getScanCost()`.
- **The dead man's switch.** A script that sets nothing for `getScriptTimeout()` seconds (5 by default) has lost the Helm, as if its computer
  had gone. Setting means `setInput`, `setDampener`, `setRcsLock` or an autopilot command. A script that only waits renews with
  `setDampener(true)` every second or two, and only while `hasControl()` is true (it would take the Helm back from a pilot otherwise).
  `setOnScriptLoss("hold")` (the default) parks the vessel when the script is lost; `"coast"` lets it drift.
- **Energy.** Flying costs what the thrusters burn, nothing more. Some blocks pay for a reading in Forge Energy from their own buffer: a
  Vessel Sensor's `scan()` (200 FE) and each `range()` ray (20 FE), a listening Vessel Sensor (a scan's energy each second), a Jump Drive's
  jump (`getPlaces()` gives each place's `cost`), a Mag Clamp's pull. A turtle's Ore Prospector burns turtle fuel per `scan()`
  (`getScanFuel()`). Short of it, the call fails with a Lua error that says so (`Out of power...`, `Out of fuel`).
- **Coordinates.** World places and directions are blocks east (x), up (y) and south (z). The Helm's `getVelocity()` is along the Helm's own
  axes instead (surge forward, sway right, heave up).

## Finding your vessel and its blocks

A peripheral's type is its block's id. Put the computer **on the vessel**, beside the block or joined to it by a wired modem, and find each
block by its type:

```lua
local helm   = peripheral.find("void_reclaimer:helm")           -- flies the vessel
local drive  = peripheral.find("void_reclaimer:jump_drive")     -- jumps
local radar  = peripheral.find("void_reclaimer:vessel_sensor")  -- contacts and the rangefinder
local sky    = peripheral.find("void_reclaimer:sky_sensor")     -- weather and clouds
local thrust = peripheral.find("void_reclaimer:chemical_thruster")
if not helm or not helm.isOnShip() then
  printError("Put this computer on the ship, beside the Helm or on a wired modem.")
  return
end
print("Vessel " .. (helm.getVesselName() or "with no name") .. ", " .. helm.getThrusterCount() .. " thrusters")
```

The blocks a ship script uses:

| Block | Type | For |
|---|---|---|
| Helm | `void_reclaimer:helm` | flying, autopilot, docking, where the ship is and how it moves, its events |
| Chemical, Ion and RCS Thrusters, Bio Engine | `void_reclaimer:chemical_thruster`, `ion_thruster`, `rcs_thruster`, `bio_engine` | `setPower(0 to 15)`, `setPowerNormalized(0 to 1)`, `getPower()`, `release()` (Create Propulsion's names; a set power holds it from redstone and the Helm until `release()` or the computer goes or reboots; out of range is clamped as Propulsion's is), `getThrottle()`, `getForce()`, `isFiring()` |
| Reaction Wheel Gyroscope | `void_reclaimer:reaction_wheel_gyroscope` | `setTurn(pitch, yaw, roll)` (each -1 to 1, as the Helm's axes; held from the Helm until `release()` or the computer goes or reboots; out of range is clamped), `getTurn()` and its energy |
| Airship Propeller | `void_reclaimer:airship_propeller` | `setPower(0 to 15)`, `setPowerNormalized(0 to 1)` (its push from none to full while held, out of range clamped; full with no computer), `getPower()`, `release()`, `isActive()`, `getThrust()`, `getAirflow()` |
| Hull Battery | `void_reclaimer:hull_battery` | `getEnergy()`, `getEnergyCapacity()`, `getTransferRate()` |
| Strapped Fuel Tank | `void_reclaimer:strapped_fuel_tank` | `getTank()`, `getFilled()`, `getPieces()`, each for the whole tank |
| Jump Drive | `void_reclaimer:jump_drive` | jumps to the owner's places |
| Vessel Sensor | `void_reclaimer:vessel_sensor` | other vessels in reach, the `range()` rangefinder |
| Sky Sensor | `void_reclaimer:sky_sensor` | `getWeather()`, `getCloud()` |
| Mag Clamp, Asteroid Tug | `void_reclaimer:mag_clamp`, `asteroid_tug` | holding another ship, towing a rock |
| Hull Door and Pressure Door, Sliding Hatch and Blast Door, Iris Hatch | `void_reclaimer:hull_door`, `sliding_hatch`, `iris_hatch` | doors |
| Airlock Panel | `void_reclaimer:airlock_panel` | `cycle()`, `openDoor(door)`, `getState()`: a room whose doors open one at a time |
| Hull Lamp, Light Strip, Nav Light | `void_reclaimer:hull_lamp`, `light_strip`, `nav_light` | lights |

Many of them answer the same names: a Jump Drive and a Hull Battery both have `getEnergy()`. `peripheral.find` with the type picks the
right one.

## Where the ship is and how it moves

```lua
local helm = peripheral.find("void_reclaimer:helm")
local at = helm.getPosition()            -- { x, y, z } in the world; nil in a vessel's plot with no vessel loaded
local att = helm.getAttitude()           -- { pitch, roll, heading } in degrees: nose above the horizon, roll right, compass bearing
local v = helm.getVelocity()             -- { surge, sway, heave, speed } in blocks a second, along the Helm's axes
local spin = helm.getSpin()              -- { rollRight, noseUp, yawRight } in degrees a second
print(("at %.0f %.0f %.0f, heading %.0f, %.1f b/s"):format(at.x, at.y, at.z, att.heading, v.speed))
print("top speed " .. helm.getSpeedCap() .. ", best push " .. helm.getAcceleration() .. " b/s^2")
```

More readings: `getG()` (the G-force on the blocks, with the load they wear at), `getSupplies()` (fuel and energy across the thrusters),
`getTranslation()` and `getRotation()` (how well it can push and turn each way, 0 to 1), `getWear()` (its blocks' condition),
`getGravity()`, `getBlackHoles()` and `getOrbit()`. The bundled `here` program prints most of these.

## Flying by hand: setInput

`setInput(surge, sway, heave, roll, pitch, yaw)` gives the six axes a pilot has, each -1 to 1: forward, right, up, roll right, nose up and
**turn left**. The computer becomes the Helm's script, and its input stands until it sets another, `clearInput()`, or is silent too long.
`setDampener(on)` stops the drift on every axis left at 0; `setRcsLock(on)` stops the spin on every turn axis left at 0 and holds the
heading. Both are on when a computer first takes the Helm. `getInput()` reads back what the script set.

```lua
local helm = peripheral.find("void_reclaimer:helm")
helm.setInput(1, 0, 0, 0, 0, 0)  -- full ahead
sleep(3)                          -- under the dead man's switch (getScriptTimeout)
helm.setInput(0, 0, 0, 0, 0, 0)  -- the dampener stops the ship
sleep(3)
helm.clearInput()                 -- let go: the Helm is empty, or parked
```

## Autopilot commands and how they end

Five commands fly the ship for you, one at a time; each new one takes the place of the last:

| Command | What it does | Ends by itself |
|---|---|---|
| `faceDirection(x, y, z)` | turns the nose along a world direction and holds it | no |
| `faceVelocity()` | keeps the nose along the way the ship goes | no |
| `holdPosition()`, `holdPosition(x, y, z)` | keeps the Helm at a spot: here, or the spot (as `getPosition()` reads it) | no |
| `matchVelocity()` | keeps pace with the nearest other vessel in range | `out_of_range` |
| `approachDock()` | flies in to the nearest free Docking Clamp in range | `docked`, `refused`, `not_ready`, `out_of_range` |

Each answers `true` when the Helm took it: `false` when a pilot sits there or a clamp holds the ship (and for `approachDock()` when no
clamp is free). Every command also ends with
`clearAutopilot()`, the next command, `clearInput()`, a pilot (`pilot`), a clamp, or the script's loss.

`getAutopilot()` reads the command that stands: its `command`, its `serial` (each command at a Helm takes the next number), and for
`faceDirection` and `faceVelocity` a `reached` flag (the nose within 2 degrees), for `approachDock` a `phase` (`approaching`, `waiting`,
`closing`). When a command ends, the Helm tells `vr_autopilot_done` to the computers that called `listen()`, with the command's name, how
it ended, its serial and whether the script itself ended it.

**Waiting for the end, the safe way.** CC drops an event that arrives while a program waits for a main-thread call, so a loop that calls
the Helm can miss `vr_autopilot_done`. The Helm keeps the last end: `getLastAutopilotEnd()` gives `{ serial, command, reason, byScript }`.
Keep the `serial` of your command, and each time round the loop compare:

```lua
local helm = peripheral.find("void_reclaimer:helm")
helm.listen()
helm.faceDirection(1, 0, 0)                  -- nose east
local serial = helm.getAutopilot().serial
while true do
  local now = helm.getAutopilot()
  if now and now.serial == serial and now.reached then
    print("Facing east.")
    break
  end
  local over = helm.getLastAutopilotEnd()
  if over and over.serial == serial then
    print("Ended: " .. over.reason)
    break
  end
  if helm.hasControl() then helm.setDampener(true) end  -- speak for the dead man's switch
  sleep(0.5)
end
```

## Docking

A station's **Docking Clamp** takes a ship whose block touches its face, lined up within a few degrees, while the clamp has a redstone
signal. From the ship, `getApproach()` reads the way in to the nearest free clamp in range (64 blocks): `distance`, `closing`, `drift`,
`yaw` and `level` off, the `tolerance`, `powered`, `faceClear`, `ready`, and the station's name. `approachDock()` flies in by itself. Once
docked, `isDocked()` is true and `getDockedTo()` names the station.

From the station, the clamp's own peripheral (`void_reclaimer:docking_clamp`) has `dock()`, `release()`, `isDocked()`,
`getDockedName()` and `getStatus()`, and tells `vr_docked` and `vr_undocked`.

**Docking restarts the ship's computer.** The ship joins the station, which moves its blocks, and CC starts a moved computer again. Put a
script that must carry on in `startup.lua`. The Helm keeps `vr_docked` for ten seconds and hands it to the first computer that calls
`listen()`; a computer that starts already docked hears `vr_docked_here` once (the station's name and the clamp's place).

The bundled `dock` program is the whole of it; its loop, cut down:

```lua
local helm = peripheral.find("void_reclaimer:helm")
if not helm.getApproach() then printError("No free clamp in range.") return end
helm.listen()
if not helm.approachDock() then printError("The Helm did not take the command.") return end
local serial = (helm.getAutopilot() or {}).serial
local timer = os.startTimer(0)
while true do
  local event, a1, a2, a3 = os.pullEventRaw()
  if event == "terminate" then
    helm.clearAutopilot()
    return
  elseif event == "timer" and a1 == timer then
    if helm.hasControl() then helm.setDampener(true) end
    local over = helm.getLastAutopilotEnd()
    if serial and over and over.serial == serial and over.command == "approachDock" then
      print("Ended: " .. over.reason)
      return
    end
    local a = helm.getApproach()
    if a then print(("%.1f blocks out, ready: %s"):format(a.distance, tostring(a.ready))) end
    timer = os.startTimer(1)
  elseif event == "vr_autopilot_done" and a2 == "approachDock" then
    print("Ended: " .. a3)
    return
  end
end
```

## Sensors: contacts and the rangefinder

A **Vessel Sensor** runs on Forge Energy and lists the vessels in reach (`getRange()`, 512 blocks), nearest first: `scan()` gives each
contact's `id`, `name`, offset `x`, `y`, `z` from the sensor, velocity, `speed`, `distance`, size, `mass`, and for a station `docked` with
the `dockedNames` its clamps hold. Its own vessel is left out. After `listen()` it tells `vr_vessel_entered`, `vr_vessel_left` and
`vr_vessel_sensor_unpowered`.

`range(dx, dy, dz [, reach])` is the **rangefinder**: one ray along a world direction, `nil` when the way is clear, else
`{ distance, x, y, z, block, vessel }` for the first block it meets (a world block, or another vessel's). It passes through the sensor's
own vessel. Use it before you fly toward something:

```lua
local radar = peripheral.find("void_reclaimer:vessel_sensor")
local contacts = radar.scan()
local c = contacts[1]
if c then
  local hit = radar.range(c.x, c.y, c.z, c.distance)
  if hit and hit.vessel ~= c.name then
    print(("Something is in the way: %s, %.0f blocks out"):format(hit.block, hit.distance))
  else
    print("Clear to " .. (c.name ~= "" and c.name or c.id))
  end
end
```

Other readings: a **Sky Sensor** has `getWeather()` (space weather: `state`, `secondsLeft`) and `getCloud()` and tells
`vr_weather_warning`, `vr_weather_started` and `vr_weather_ended`; the Helm has `getBlackHoles()`, `getOrbit()` and tells
`vr_black_hole_found`, `vr_orbit_entered` and `vr_orbit_left`.

## Jumps

A **Jump Drive** charges with Forge Energy; the drives aboard one vessel pool their charge (`getVesselEnergy()`, `getVesselCapacity()`,
`getDrives()`). It jumps to the places its **owner** knows (the player who placed it): `getPlaces()` lists them, marks first, each with
`name`, `kind`, place, and aboard a vessel the `distance`, `cost` in FE (for the mass of the vessel and every hull joined to it) and a `reason` when a jump there could not start now.
`canJump(name)` answers `true`, or `false` and why (`not_deep_space`, `no_vessel`, `unknown_place`, `spooling`, and more).
`jump(name)` starts the spool (10 seconds); `cancel()` stops it, and nothing is paid; `getSpool()` reads it. Jumps work only in deep space.
A jump that would take a station along is refused (`station`) unless you say so, `jump(name, {station = true})`; one of a vessel tied to a fixed block
(`tied`) unless you say `{force = true}`, which breaks the joint as the vessel jumps.

```lua
local drive = peripheral.find("void_reclaimer:jump_drive")
drive.listen()
local ok, why = drive.canJump("Home")
if not ok then printError("Cannot jump: " .. why) return end
drive.jump("Home")
while true do
  local event, _, place, a, b = os.pullEvent()
  if event == "vr_jumped" then
    print(("Jumped %.0f blocks to %s for %.0f FE"):format(a, place, b))
    break
  elseif event == "vr_jump_stopped" then
    print("Stopped: " .. a)
    break
  end
end
```

`vr_jump_spooling` tells the spool's start, with the place, the seconds to go and the cost.

## Stations and their peripherals

A station is a vessel that holds still. Its blocks:

| Block | Type | What a computer does there |
|---|---|---|
| Station Core | `void_reclaimer:station_core` | `getName()`, `setName(name)`, `assemble()`, `disassemble()`, `preview()`, `getPosition()`, `getFilledSlots()`, `getChestSize()`, `getDronesCharging()`; CC's own `list()`, `pushItems()` and `pullItems()` reach its chest |
| Station Anchor | `void_reclaimer:station_anchor` | holds the station still while it has charge: `getHold()`, `setHold(hold)`, `isHolding()`, `getTimeLeft()`, `getEnergyUse()`, `getHoldCost()`; it assembles as the core does |
| Docking Clamp | `void_reclaimer:docking_clamp` | `dock()`, `release()`, `getStatus()`, `setKeepRocks(keep)`; events `vr_docked`, `vr_undocked`, `vr_rock_kept`, `vr_rock_let_go` |
| Mag Clamp | `void_reclaimer:mag_clamp` | `setOn(on)`, `isLocked()`, `isPulling()`; events `vr_mag_locked`, `vr_mag_let_go` |
| Asteroid Tug | `void_reclaimer:asteroid_tug` | `grab()`, `release()`, `isHolding()` |
| Relay | `modem` and `void_reclaimer:relay` | a modem over the relay network (`open(channel)`, `transmit(...)`, `rednet` works), `isOnline()`; events `vr_relay_offline`, `vr_relay_online` |
| Uplink Seat | `void_reclaimer:uplink_seat` | read-only: `isOccupied()`, `getOccupant()` |

Any block with a Control Panel setting (the Gravity Generator, the Artificial Mass, the Station Anchor, and addons' blocks) also has the
type `void_reclaimer:control_settings`: `getSettings()` and `setSetting(...)` read and write what the Control Panel shows. A block that
owns its name (the Station Core, the Station Anchor, the Backup Core) has `getLabel()` and `setLabel(name)`.

```lua
-- Keeps a station held while its anchor has more than a minute of charge, and says when it runs low.
local anchor = peripheral.find("void_reclaimer:station_anchor")
anchor.setHold(true)
while true do
  local left = anchor.getTimeLeft()
  if left >= 0 and left < 60 then print("Anchor: " .. left .. " seconds of charge left") end
  sleep(10)
end
```

## Three complete programs

The first two are bundled in CC's ROM now (the owner's "Build it", n1214w-idea-vr-goto-intercept): run `vr goto <x> <y> <z>` or
`vr intercept` on any computer aboard, and `help goto` or `help intercept` for what they do. The bundled copies, in `/rom/programs/`, add
what a shipped program needs around the bones below: a plain usage line, a plain word for each missing block, one status line, Ctrl+T to stop
and how each command ended. `intercept` waits for each command's end in one loop that reads `os.pullEventRaw` and a one-second timer (as
`dock` does) in place of `parallel.waitForAny`, and the bundled `goto` leaves the Helm's `setOnScriptLoss` as it was set. The third, alarm,
stays here.

**1. goto: fly to a spot and hold it.** `holdPosition(x, y, z)` never ends by itself, so the program watches the distance and stops
watching once the ship is there; the Helm goes on holding the spot until the script is lost, then parks (`setOnScriptLoss`).

```lua
-- goto <x> <y> <z>: flies this vessel to a spot in the world and holds it there.
local args = { ... }
local x, y, z = tonumber(args[1]), tonumber(args[2]), tonumber(args[3])
if not (x and y and z) then print("Usage: goto <x> <y> <z>") return end
local helm = peripheral.find("void_reclaimer:helm")
if not helm or not helm.isOnShip() then printError("No Helm on a ship found.") return end
if helm.getPilot() then printError(helm.getPilot() .. " sits at the Helm.") return end
helm.setOnScriptLoss("hold")
if not helm.holdPosition(x, y, z) then printError("The Helm did not take the command.") return end
local serial = helm.getAutopilot().serial
while true do
  local at = helm.getPosition()
  local far = math.sqrt((at.x - x) ^ 2 + (at.y - y) ^ 2 + (at.z - z) ^ 2)
  local speed = helm.getVelocity().speed
  print(("%.1f blocks to go at %.1f b/s"):format(far, speed))
  if far < 0.5 and speed < 0.1 then print("There. The Helm holds the spot.") return end
  local over = helm.getLastAutopilotEnd()
  if over and over.serial == serial then printError("Ended: " .. over.reason) return end
  if helm.hasControl() then helm.setDampener(true) end
  sleep(1)
end
```

**2. intercept: turn toward the nearest contact and match its speed.** A Vessel Sensor and the Helm on one ship.

```lua
local helm = peripheral.find("void_reclaimer:helm")
local radar = peripheral.find("void_reclaimer:vessel_sensor")
local c = radar.scan()[1]
if not c then print("Nothing in reach.") return end
local hit = radar.range(c.x, c.y, c.z, c.distance)  -- one ray, 20 FE
if hit and hit.vessel ~= c.name then printError("Something is in the way: " .. hit.block) return end
helm.listen()
helm.faceDirection(c.x, c.y, c.z)
local serial = helm.getAutopilot().serial
repeat
  if helm.hasControl() then helm.setDampener(true) end  -- speak for the dead man's switch
  sleep(0.5)
  local now = helm.getAutopilot()
until not now or now.serial ~= serial or now.reached
print("Facing " .. (c.name ~= "" and c.name or c.id) .. "; matching its speed.")
helm.matchVelocity()
serial = helm.getAutopilot().serial
-- One thread only listens, so no call of its own drops the event; the other speaks for the dead man's switch.
local function hear()
  while true do
    local _, _, command, reason, number = os.pullEvent("vr_autopilot_done")
    if number == serial then
      print("Lost it: " .. reason)
      return
    end
  end
end
local function speak()
  while true do
    if helm.hasControl() then helm.setDampener(true) end
    sleep(1)
  end
end
parallel.waitForAny(hear, speak)
```

This is the pattern for any script that must call blocks while it waits for an event: `parallel.waitForAny` with one thread that only
listens.

**3. alarm: sound a siren on a hard hit, and say who took the chair.** Events only, built from the Helm's own example.

```lua
local helm = peripheral.find("void_reclaimer:helm")
helm.listen()
while true do
  local event, _, a, b = os.pullEvent()
  if event == "vr_ship_crash" or (event == "vr_ship_hit" and a > 5) then
    redstone.setOutput("top", true) sleep(2) redstone.setOutput("top", false)
  elseif event == "vr_pilot_seated" then
    print(a .. " took the Helm")
  elseif event == "vr_pilot_left" then
    print(a .. " left the Helm")
  end
end
```

## Gotchas

- **Listening is not saved.** Call `listen()` again whenever the program starts: after the computer, the chunk or the world restarts, and
  after docking, which restarts the computer.
- **Events can be lost while a call waits.** A program that calls a block between events can miss one. Keep one thread that only listens
  (`parallel.waitForAny`), or read the end after the fact (`getLastAutopilotEnd()` with the command's `serial`).
- **A pilot or a clamp takes over silently.** `setInput` and the commands are not kept while a player sits at the Helm or a clamp holds the
  ship; check `hasControl()` before you assume the ship is yours, and wait for `vr_pilot_left` or `vr_undocked` to fly again.
- **`holdPosition()` with no numbers means here, now.** Renewing it that way moves the spot to wherever a shove carried the ship: renew with
  `setDampener(true)`, or give the three numbers again.
- **`approachDock()` needs a powered clamp.** It does not fly in to a clamp only a computer's `dock()` or a hand works; a redstone signal
  at the clamp is enough. It waits 30 seconds off a clamp that will not take the ship, then ends `not_ready`.
- **The Relay is a modem first.** `peripheral.getType` answers `modem`; ask `peripheral.hasType(name, "void_reclaimer:relay")`, and on a
  wired network a Relay is named `modem_N`.
- **Positions can be nil.** `getPosition()` is nil in a vessel's plot with no vessel loaded there; a turtle's `getFacing()` is nil on a
  vessel turned off every compass way.
- **Yaw is positive to the left** in `setInput`, unlike the spin readings (`yawRight`).
- **The computer must be aboard.** The Helm's rule: a computer on the vessel, beside the Helm or on a wired modem.

## Other mods on a ship

Every mod a ship is built with is required by Void Reclaimer, and several add their own CC peripherals beside ours. Read from their jars
(class and function names only, 2026-12-14); each mod's own docs tell what the functions take and return. Find their types with
`peripheral.getNames()` and `peripheral.getType(name)`.

- **Create** (6.0.10): its gauges and controllers. Speedometer `getSpeed`; Stress Gauge `getStress`, `getStressCapacity`; Rotation
  Speed Controller `setTargetSpeed`, `getTargetSpeed`; Sequenced Gearshift `rotate`, `move`, `isRunning`; Creative Motor
  `setGeneratedSpeed`; Sticker `extend`, `retract`, `toggle`, `isExtended`, `isAttachedToBlock`; Display Link and Nixie Tube (text);
  the train Station, Signal and Track Observer; and the logistics blocks (Packager, Repackager, Frogport, Postbox, Stock Ticker, Redstone
  Requester, Table Cloth).
- **Create Aeronautics** (1.3.2): none in Aeronautics or Offroad themselves; the **Simulated** mod it bundles adds the ship sensors:
  Velocity Sensor `getVelocity`; Gimbal Sensor `getAngles`, `getAnglesRad`; Altitude Sensor `getHeight`, `getAirPressure`; Optical Sensor
  `hasHit`, `getDistance`, `getBlock`, `getRange`, `setRange`; Nav Table `getRelativeAngle`; Directional Link `getClosestAngle`;
  Modulating Link `getClosestDistance`; Docking Connector `getConnectedName`; Name Plate `getName`, `setName`; Swivel Bearing
  `getTargetAngle`; Torsion Spring `getAngle`, `getLimit`, `setLimit`, `isRunning`; Linked Typewriter `getPressedKeyCodes`.
- **Create Propulsion** (1.1.5): its thrusters take a throttle from a computer, with the names ours take too: Thruster, Ion Thruster and Solid Fuel
  Thruster `setPower`, `setPowerNormalized`, `getPower`, `getObstruction`, thrust and airflow readings and their fuel or energy; Vector
  and Liquid Vector Thrusters `setVector`, `setThrust` and the vector readings; Creative Thruster and Creative Vector Thruster; Stirling
  Engine `getRpm`, `setSpeed`, `setActive`; Coral Generator; Redstone Transmission `getShiftLevel`, `setShiftLevel`; Tilt Adapter
  `setTargetAngle`.
- **Create Crafts & Additions** (1.7.2): Electric Motor `setSpeed`, `getSpeed`, `stop`, `rotate`, `translate`, `getEnergyConsumption`;
  Servo Motor (angles, `assemble`, `disassemble`); Modular Accumulator `getEnergy`, `getCapacity`, `getPercent`; Portable Energy
  Interface; Redstone Relay; Digital Adapter (a text display and kinetic readouts).
- **TFMG**, **Sable**, Create: Advanced Electricity and Create: Advanced Computer Technic add **no** CC peripherals.

Our Helm reads and flies the ship through its own steering; it does not drive another mod's thrusters, and those mods' peripherals do not
know our Helm. A script can use both: our Helm for attitude and autopilot, Simulated's sensors for altitude, Propulsion's for a throttle.
