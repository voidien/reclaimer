# CC: Tweaked peripherals

Each `## ` section below is also a help page in every computer (`help vr/<page>`, with `help vr/index` listing every function): after an edit here run `python3 tools/cc_wiki.py --rom` and commit the pages.

Void Reclaimer works with **CC: Tweaked** (optional). Put a computer next to one of our blocks, or connect it with a wired
modem, and `peripheral.wrap(side)` gives you the functions below. Without CC: Tweaked installed none of this is loaded.

**Coding a ship?** Start with the tutorial `docs/cc/ships-guide.md`: finding the Helm and the ship's blocks, flying by autopilot and waiting
for its end, docking, sensors, jumps, stations, complete programs and the other mods' peripherals. `python3 tools/cc_wiki.py --html OUT`
builds a wiki page with that guide, this reference, an index of every function (and which bundled programs call it) and the coverage.

Functions run on the server thread (`mainThread = true`), so they always see the block's current state. Control
functions follow the same rules as a player: anything a computer can do, a player could do by hand or with redstone.

## Events
Some blocks tell a computer when something happens, so a script waits instead of asking over and over. Such a block has `listen()`
and `stopListening()`, and an "Events" table below. Call `listen()` once, then wait with `os.pullEvent`:

```lua
local fabricator = peripheral.wrap("left")
fabricator.listen()
while true do
  local event, side, recipe, made = os.pullEvent("vr_fabricator_done")
  print(recipe .. " is done")
end
```

- Every event's name starts `vr_`. Its first value is the name the computer knows the block by (a side, or a wired modem's name for
  it), as `peripheral.getName` gives it; the event's own values follow.
- `listen()` answers `false` if the computer was listening already, `stopListening()` `false` if it was not.
- Listening is not saved: a script calls `listen()` again when it starts, after the computer or the world restarts, and when the
  block's chunk loads again after unloading (the block is cut off from every computer then, as `peripheral` events show).
- A call to a block waits for the game's next tick, and CC drops an event that arrives while a program waits for one (it is not queued), so
  two events in one tick are heard as one by a program that makes a call after the first. A script that must call blocks when it hears
  keeps one thread that only listens and writes down what it hears, with `parallel.waitForAny` (`roll-call`), or asks its blocks before
  the action whose event it waits for and calls nothing between (`dispatch`), or, for the end of its own autopilot command, reads the end
  from the Helm after the fact (`getLastAutopilotEnd()`, matched by the `serial` that `getAutopilot()` gave the command: `dock`). A
  real-computer GameTest of such a script fires two events in one tick.

## Factory machines (`MachinePeripheral`)

| Block | Function | Returns |
|---|---|---|
| Cloud Siphon | `getDensity()` | cloud density at the siphon as of its last sample (0 outside a cloud, sampled once a second) |
| | `getPower()` | shaft (and addon) power, 1 at 64 RPM |
| | `getSpeed()` | shaft speed in RPM |
| | `getStatus()` | what it is doing, as the word its goggles go by, as of its last tick: `"making"`, or why it makes nothing: `"no_cloud"` (outside a cloud), `"thin"` (the dust is thinner than it works in), `"full"` (its output is full) or `"no_power"`; the Holo Projector's Cloud Siphon readout says the same in a line ("Making Silicon Grit", "Waiting: output full") |
| | `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| | `getItems()` | output slots: `{ [slot] = { name = "...", count = n } }` (empty slots left out) |
| Electrolyzer | `getProgress()` | progress toward the next batch, 0 to 1 |
| | `getSpeed()` | shaft speed in RPM |
| | `getTanks()` | `{ water, oxygen, hydrogen }`, each `{ name, amount, capacity }` in mB |
| Spinner | `getProgress()` | progress toward the next thread, 0 to 1 |
| | `getSpeed()` | shaft speed in RPM |
| | `getItems()` | input (slot 1) and output (slot 2) |

Example:

```lua
local siphon = peripheral.find("void_reclaimer:cloud_siphon")
print(("density %.2f, %d FE"):format(siphon.getDensity(), siphon.getEnergy()))
```

## Dyson launch chain (`DysonPeripheral`)
The Launch Complex fires on its own once wound up; a program can assemble or set it down but cannot make it launch, as a player cannot either.

| Block | Function | Returns |
|---|---|---|
| Launch Controller | `isAssembled()` | whether the ring is complete and the pad filled |
| | `assemble()` | assembles the complex: `assembled`, `already_assembled`, `ring_incomplete`, `blocked` or `failed` |
| | `disassemble()` | sets it down: `disassembled`, `not_assembled` or `failed` |
| | `getProgress()` | wind-up of the next launch, 0 to 1 |
| | `getLaunches()` | payloads this complex has fired |
| | `getSpeed()` | shaft speed in RPM |
| | `hasPayload()` | whether a payload is loaded |
| | `getItems()` | its two payload slots: `{ [slot] = { name, count } }` |
| | `getSphere()` | the Dyson Sphere (below) |
| | `listen()`, `stopListening()` | starts and ends this computer's events from it (see "Events" at the top) |
| Kinetic Drive Base (old, inert) | `isAssembled()` | whether the Payload Chamber and Barrel Nozzle sit on top of it |
| | `getProgress()` | wind-up of the next launch, 0 to 1 |
| | `getLaunches()` | payloads this driver has fired |
| | `getSpeed()` | shaft speed in RPM |
| | `hasPayload()` | whether the chamber above holds a payload |
| | `getSphere()` | the Dyson Sphere (below) |
| Payload Chamber | `getItems()` | its slots: `{ [slot] = { name, count } }` |
| Sub-Light Quantum Receiver | `getSpeed()` | the speed it turns the network at (RPM), 0 before any truss is launched |
| | `getStressCapacity()` | the stress capacity it adds, in SU |
| | `getSphere()` | the Dyson Sphere (below) |

The Launch Controller's events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_launch` | the payload as `{name, count}`; how many satellites and how many trusses it counted for (both 0 when something stopped the launch from counting, the payload still used up, and both 0 too for a Cargo Relay, which never counts in the swarm: a script tells the two apart only by the payload's name for now) | the mass driver fires a payload |

`getSphere()` returns `{ satellites, trusses, shellTotal, tier, shellProgress, sunlight, satellitesLaunched, satellitesWorn }`: the
live satellites (launched and not yet worn out; until 2026-12-08 every one launched, as none wore), the trusses launched, the sky tier
(0 to 4; it never falls as satellites wear), how much of the shell is built (0 to 1), how much of the star's light still reaches deep
space (1 to 0), every satellite ever launched, and those that wore out (the config `dyson.satelliteLifeTicks` after their launch).

```lua
local driver = peripheral.find("void_reclaimer:kinetic_drive_base")
local s = driver.getSphere()
print(("tier %d, shell %.0f%%"):format(s.tier, s.shellProgress * 100))
```

## Terraforming Spire (`SpirePeripheral`)

| Function | Returns |
|---|---|
| `isAssembled()` | whether the frame is complete and the column filled |
| `assemble()` | assembles the tower, like a sneak-use: `assembled`, `already_assembled`, `frame_incomplete`, `blocked` or `failed` |
| `disassemble()` | sets it down: `disassembled`, `not_assembled` or `failed` |
| `getSpeed()` | shaft speed in RPM |
| `isCharging()` | whether the tower is charging for a pulse |
| `isWaiting()` | whether the charge is full and held while another tower in the same sector pulses; it pays when that pulse ends, or never if that pulse restored the sector |
| `getCharge()` | how far the charge has come, 0 to 1 (0 when none is under way) |
| `getMirroredLight()` | how many times as fast it charges in the Dyson swarm's mirrored light: 1 with no light satellites, rising evenly to 1.5 at 500 (config `dyson.earthLightBonus`); 1 off Ruined Earth |
| `getCost()` | what one pulse burns: `catalysts`, and `water`, `slurry` and `oxygen` in mB |
| `getStock()` | what is loaded: `catalysts`, and `water`, `slurry` and `oxygen` in mB |
| `isRunning()` | whether a Genesis Pulse is sweeping out from this Spire's tower |
| `getProgress()` | how far the running pulse has swept, 0 to 1 (0 when idle) |
| `getPulses()` | pulses finished at this Spire |
| `getRadius()` | blocks from the tower's centre to the far edge of its sector (0 off the planet) |
| `getSector()` | this tower's sector: `column` and `row` (1 to 4 from the north-west) and `restored`; nil off the planet or in another dimension |
| `getSectors()` | 16 booleans, row by row from the north-west: which sectors are restored, read from any dimension |
| `getRestoredCount()` | how many sectors are restored, 0 to 16 |
| `pulse()` | charges and fires the Genesis Pulse like a right-click or redstone pulse: `true` when the charge starts, or `false` and a reason: `"busy"`, `"wrong_world"` (only on ruined Earth), `"not_assembled"`, `"off_planet"`, `"sector_restored"`, `"no_profile"` (also when its biome is missing), `"no_catalyst"`, `"no_water"`, `"no_slurry"`, `"no_rotation"`, `"sector_busy"` (another tower in the sector is charging or pulsing) |
| `listen()`, `stopListening()` | starts and ends this computer's events from it (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_sector_restored` | the sector, numbered from 0 row by row from the north-west; how many sectors are restored now | any sector of the planet is restored, by this tower or another |

```lua
local spire = peripheral.find("void_reclaimer:terraforming_spire")
if not spire.isAssembled() then print(spire.assemble()) end
local ok, why = spire.pulse()
if not ok then print("no pulse: " .. why) end
while spire.isCharging() do sleep(1) end
while spire.isRunning() do print(("%.0f%%"):format(spire.getProgress() * 100)) sleep(1) end
```

## Spawn and travel (`SpawnTravelPeripherals`)
Read-only.

| Block | Function | Returns |
|---|---|---|
| Backup Core | `getName()` | its name |
| | `getOwner()` | the owner's name (or UUID), nil before anyone placed it |
| | `getCharges()`, `getMaxCharges()` | respawn charges stored, and the most it holds |
| | `getSunProgress()` | sunlight's progress toward the next charge, 0 to 1 |
| | `isListed()` | whether it is on its owner's list, the cores the death screen offers: false while it waits for a slot, before anyone placed it and while its owner is offline |
| | `isWaiting()`, `getWaitingPlace()` | whether it waits for a slot (the owner has three cores listed already), and its place in that line counting from 1 (0 when it is not waiting) |
| Tether Anchor | `getTethered()` | names of the players clipped to it |
| Atmospheric Portal Frame | `getPortal()` | nil if this block is not part of a closed frame, else `{ lit, width, height, axis }` (interior size; axis `"x"` or `"z"`) |

The Tether Anchor and the portal frame have no block entity, so they are attached through CC's block capability; the
functions are the same to a computer.

## Ship thrusters (`ThrusterPeripheral`)
A computer sets a Chemical, Ion or RCS Thruster's or a Bio Engine's power with Create Propulsion's names (the owner's answers of 2026-12-14, `n1214e-q-thr-*`), or with redstone as a player does (`redstone.setAnalogOutput(side, 0 to 15)`). **A set power holds the thruster:** redstone is not read and a Helm flies the ship with the other thrusters, leaving this one out (it neither commands it nor counts on it), until the computer calls `release()` or goes (turned off, rebooted, broken, unloaded or cut off); then it follows redstone again. The last computer to set it holds it, and only that computer's `release()` or going ends the hold. It holds as long as the computer is on, and is not saved: after a restart the thruster follows redstone. The power is the same throttle redstone gives, through the same firing: it burns the same fuel or energy, and with none it pushes nothing. **A power out of range is clamped, as Propulsion's is** (the owner's answer of 2026-12-14): `setPower(20)` runs at 15, `setPower(-3)` at 0, and a huge number at 15 (it never wraps round to a small one); `setPowerNormalized(1.5)` runs at full and below 0 at 0. Only a power that is not a number is an error. (A reboot ends a hold too: each computer carries a nameless API of ours, `ComputerBootWatch`, that counts its starts and stops; its one function, `boots()`, is there only because CC warns of an API with none, and no script can reach it.)

| Block | Function | Returns |
|---|---|---|
| Chemical Thruster | `setPower(power)` | sets its power, a whole 0 to 15 like redstone (a fraction is dropped, as for Propulsion's); out of range is clamped to 0 or 15 |
| | `setPowerNormalized(share)` | sets its power as a share, 0 to 1, kept exactly; out of range is clamped to 0 or 1, not a number is an error |
| | `getPower()` | the power it runs at now, 0 to 15: the computer's, else a Helm's, else redstone's |
| | `release()` | gives it back to redstone; true when this computer held it |
| | `getThrottle()` | the throttle it runs at, 0 to 1: the computer's, else a Helm's, else redstone's |
| | `getForce()` | the force it pushes with right now |
| | `isFiring()` | whether it is pushing |
| | `getSpeed()` | shaft speed in RPM |
| | `getTanks()` | its fuel tank: `{ { name, amount, capacity } }` in mB |
| Ion Thruster, RCS Thruster | `setPower(power)`, `setPowerNormalized(share)`, `getPower()`, `release()`, `getThrottle()`, `getForce()`, `isFiring()` | as above |
| Reaction Wheel Gyroscope | `getTurn()`, `getEnergy()`, `getEnergyCapacity()` | how fast it is changing the ship's spin now, degrees per second squared, and its Forge Energy |
| | `setTurn(pitch, yaw, roll)` | orders a turn, each -1 to 1 as a Helm's axes (nose up, turn left, roll right) in the frame of a Helm facing the ship's own north; out of range is clamped to -1 or 1, not a number is an error. It holds until `release()` or the computer goes (or reboots), through the same rules as a Helm's order (its energy, the `gyroscopeTurn` switch, the rate, the reserve to stop, here on its own energy); a Helm steers with the other gyroscopes. No redstone |
| | `release()` | gives it back to a Helm; true when this computer held it |
| Bio Engine | the same functions as a Chemical Thruster | it is one, with its own fuels, and it only fires on ruined Earth |
| Airship Propeller | `isActive()`, `getThrust()`, `getAirflow()` | whether it is turning fast enough, and what it gives at this speed before the air's pressure (`getThrust()` by a computer's share; the goggles show the same, as the share is sent to every client) |
| | `setPower(power)`, `setPowerNormalized(share)` | scales its push from none to full while the computer holds it (a whole 0 to 15, or 0 to 1; out of range is clamped, as the thrusters' is); with no computer it pushes fully, as always. No redstone |
| | `getPower()` | the share it pushes with now, 0 to 15 (15 with no computer) |
| | `release()` | gives the full push back; true when this computer held it |
| | `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |

## Helm (`HelmPeripheral`)
A computer can fly the vessel: it gives the six axes a pilot has, and the Helm's own steering, the real thrusters, their fuel and the speed cap do the rest, so a script can never push harder than a pilot could. **The player wins:** while someone flies the vessel, from the Helm or from a Crew Station, the script's input is not used and not kept, and the same holds while a Docking Clamp holds the vessel; set it again after (`hasControl()`). The computer must be on the vessel, beside the Helm or on a wired modem.

| Function | Returns |
|---|---|
| `isOnShip()` | whether the Helm is built into a ship |
| `isParked()` | whether the parking hold is on: the Helm holds its vessel still while nobody flies it |
| `setParked(on)` | turns the parking hold on or off; off, it also ends the hold a lost script left (`isHoldingAfterScriptLoss()` then reads false), so a restarted script can let the vessel coast without taking the Helm first |
| `getMatchedVessel()` | the name of the vessel the Helm matches speed with (`""` for one with no name), or nil |
| `matchNearestVessel()` | matches speed with the nearest other vessel in range (`ship.helmMatchRange`); true when there was one |
| `clearMatchedVessel()` | ends the speed match the Helm holds (a pilot's, or the script's `matchNearestVessel()`). A `matchVelocity()` command has its own vessel and goes on: end it with `clearAutopilot()` |
| `getPilot()` | the name of whoever flies, from the Helm or from a Crew Station, or nil |
| `getCrew()` | everyone in the vessel's chairs, as a list of `{ name, seat, flies }`: `seat` is `"helm"` or `"station"`, and `flies` is true for the one who has the controls. The Helm's sitter comes first, then the Crew Stations that work with this Helm, by name |
| `giveControls(name)` | gives the controls to the player of that name, whoever flies now, and tells them both; that player must sit in this Helm or at a Crew Station that works with it. True, or false and why: `"not_seated"` (nobody of that name sits there), `"already_flies"` or `"no_vessel"` (the Helm is on no vessel) |
| `getThrusterCount()` | thrusters the Helm found on its ship |
| `getTranslation()` | how well the ship can push each way, 0 to 1: `{ forward, back, right, left, up, down }` |
| `getRotation()` | how well it can turn each way: `{ rollRight, rollLeft, noseUp, noseDown, yawLeft, yawRight }` |
| `getSupplies()` | `{ fuel, fuelCapacity, energy, energyCapacity }` across the ship's thrusters |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the Helm's own buffer, and its size (config `ship.helmFeBuffer`, 1,000): it charges the pilot's body, and flying uses none of it |
| `getPilotCharge()` | the energy a second the Helm gave its pilot's body at its last look, about a second ago; 0 while it charges no one (nobody sits, no power, a full body, or a sun as strong) |
| `getVelocity()` | the ship's speed along the Helm's axes, blocks per second: `{ surge, sway, heave, speed }`; an idle Helm (no pilot, script or parking hold) reads it too, and a parked vessel at rest reads 0 |
| `getSpeedCap()` | the Helm's top speed, blocks per second, the config `ship.helmSpeedCap` (100 by default): the keys, a script's axes and the Helm's holds stop adding speed there. 0 on no ship |
| `getAcceleration()` | the most the thrusters can speed the vessel up one way, blocks per second squared (their strongest push over the vessel's mass, as the pilot's black hole row reads it, worked out when asked, so an idle Helm tells it too); 0 on no ship or when the mass is not known |
| `getG()` | the G-force the vessel's blocks feel, in g: `{ reading, load, limit }`: `reading` is what its furthest block is pulled this tick, `load` the reading as it builds up and cools down (what wears the blocks, the number a body's meter shows) and `limit` the load they hold before they wear (the config `blockWear.gLimit`; 0 when G-force wear is off), so a script can ease off before they do. A black hole's pull on every block alike is not felt. All 0 on no ship, or in the tick or two before the vessel has been read |
| `getSpin()` | its turning rate, degrees per second, as the pilot reads it: `{ rollRight, noseUp, yawRight }`; an idle Helm reads it too |
| `getAttitude()` | degrees: `{ pitch, roll, heading }` (nose above the horizon, roll to the right, compass bearing of the nose) |
| `getVesselName()` | the vessel's name, or nil; while docked still the vessel's, not the station's |
| `getRegistryNumber()` | the vessel's registry number, such as `"VR-0412"`, or nil on a station and on no vessel |
| `setVesselName(name)` | names the vessel, docked or not; `""` takes its name away. An error on no vessel, or for a name longer than a block's may be |
| `isTransponderOn()`, `setTransponder(on)` | whether the vessel's name shows in others' contacts (nil on no vessel), and turning that on or off (an error on no vessel) |
| `getLogbook()` | the vessel's log, or nil: `{ distance, jumps, crashes, builtDay }`: blocks moved (jumps not counted), jumps, crashes that damaged it, and the world's day it was built on, from 1 |
| `isDocked()` | whether a station's Docking Clamp holds the vessel |
| `getDockedTo()` | the name of the station holding it, or nil when not docked or the station has no name |
| `setInput(surge, sway, heave, roll, pitch, yaw)` | flies the vessel: each axis from -1 to 1 (a value outside is held to the range; not a number is an error). Positive is forward, right, up, roll right, nose up, turn left. This computer becomes the Helm's script, in place of any other, and the input stands until it sets another, lets go, or says nothing for too long (`getScriptTimeout()`) |
| `setDampener(on)` | the script's dampener: on, the Helm stops the drift along every axis left at 0; off, the vessel coasts. On when a computer first takes the Helm. Takes the Helm too, with no axis touched |
| `setRcsLock(on)` | the script's RCS lock: on, the Helm stops the spin about every turn axis left at 0 and holds the heading; off, the vessel keeps its spin. On when a computer first takes the Helm. Takes the Helm too, with no axis touched |
| `clearInput()` | lets go of the Helm; true if this computer was its script. The Helm is then empty, or parked |
| `getInput()` | what the Helm's script last set: `{ surge, sway, heave, roll, pitch, yaw, dampener, rcsLock }`, or nil with no script |
| `hasControl()` | whether this computer's input flies the vessel now: false when it is not the Helm's script, while a player sits at the Helm, while docked, and on no ship |
| `faceDirection(x, y, z)` | autopilot: holds the nose along that way in the world (any length; east is +x, up is +y, south is +z; three zeros or not a number is an error). The Helm's own steering turns the vessel, no faster than it can stop, and holds it there. This computer becomes the Helm's script if it was not. A turn axis set with `setInput` is the script's while it is set. False when the command is not kept: a player sits at the Helm, or a clamp holds the vessel. On no ship it is kept and nothing flies (`hasControl()` says false), as with `setInput` |
| `faceVelocity()` | autopilot: keeps the nose along the way the vessel goes (prograde): past the vessel the Helm matches speed with (`matchNearestVessel()`), when it matches one, else in the world. Slower than 0.1 blocks a second (past that vessel, when matched) it asks nothing; once the nose follows a way it keeps it down to 0.05, so a speed that hovers about 0.1 does not take the way away and give it back. With the script's dampener on the Helm stops the drift, and so the turn: call `setDampener(false)` to coast nose first |
| `holdPosition()`, `holdPosition(x, y, z)` | autopilot: keeps the Helm at a spot in the world: where it is now, or `(x, y, z)` as `getPosition()` reads it. The vessel goes there, no faster than its thrusters can stop from (8 blocks a second at most unless the server's `helmHoldTopSpeed` says otherwise, and under its `helmSpeedCap`; `helmHoldClosing`, `helmHoldBraking` and `helmHoldDamping` set how briskly it closes, `helmHoldArrived` how near counts as there), and stays: shoved, it comes back. A vessel with weak thrusters closes gently and takes longer; it stops within a few hundredths of a block of the spot, a weak one a little further off. The thrusters do all of it and burn for it. The Helm's dampener does it, whatever `setDampener` says, each of the ship's axes on its own: an axis with no thruster both ways is not flown, only held still where the dampener can, so a ship with no jets up and down does not climb to a spot above it. `holdPosition()` given again means here, now: a script that renews it that way moves its spot to wherever a shove has carried it, so renew with `setRcsLock` or `setDampener`, or with the three numbers. The heading stays the script's (its RCS lock, its turn axes, not another command: one command at a time). A move axis set with `setInput` is the script's while it is set. While it stands the Helm does not keep pace with a matched vessel. It never ends by itself. Answers as `faceDirection` does; one or two numbers, or one that is not a number, is an error |
| `matchVelocity()` | autopilot: keeps pace with the nearest other vessel in range, which the command keeps as its own: `getAutopilot().vessel` names it. It is not the Helm's match (`matchNearestVessel()`, `getMatchedVessel()`, a pilot's Ctrl+Z), which it neither makes nor ends, and a vessel that match names does not change it. The Helm's dampener holds the vessel to that one's velocity, whatever `setDampener` says; an axis set with `setInput` is the script's while it is set. It works with no pilot and with the ship not parked. It ends by itself when that vessel is out of range or gone: `getAutopilot()` is nil again, the script still has the Helm, and a listening computer hears `vr_autopilot_done`. Ending it (`clearAutopilot()`, or another command, `clearInput()` or losing the script) leaves the Helm's own match as it was. Given again it picks the nearest vessel again, which may be another one. False with no vessel in range to pick (the command it had before stands, and the call still counts for `helmScriptTimeout`), on no ship, and when a command is not kept |
| `approachDock()` | autopilot: flies in to the nearest free Docking Clamp in range, the one `getApproach()` reads the way in to, until the clamp takes the vessel. The Helm turns the nose to the nearest quarter turn of the station and the up to the station's, takes off the drift across and closes at a speed that falls with the distance (the thrusters do it and burn for it, as for `holdPosition()`). The clamp is the command's until it ends: giving the command again while it stands keeps the same clamp. While the clamp would not take the vessel (no redstone signal, its face blocked, the vessel not lined up within 5 degrees, or the clamp just turned it away as misaligned) it waits with its nearest block three blocks out from the cell in front of the clamp, for 30 seconds: after 600 ticks on end waiting there (within a block of that spot, or stopped short of it: moving under a tenth of a block a second against the clamp) with the clamp never ready, the command ends `"not_ready"`. A slow flight in does not count, the count starts again whenever the clamp is ready, and giving the command again while it stands does not start it again. The clamp must have a redstone signal: the command does not fly in to a clamp that only a computer's `dock()` or a player's hand works (a computer's redstone output beside the clamp is enough). It ends by itself `"docked"`, `"refused"` (a cell the vessel would land in is taken; a refusal from before the command, a pilot's try, does not count), `"not_ready"` (the 30 seconds above) or `"out_of_range"` (its clamp is out of range, gone, or took another vessel). Docking moves the Helm and its computer into the station, and CC: Tweaked starts a moved computer again, so its `listen()` is gone: the `"docked"` end waits at the Helm's new place for 10 seconds (200 ticks) and is handed to the first computer that calls `listen()` on that Helm in time. A startup program that calls `listen()` and then pulls `vr_autopilot_done` hears it; one that starts later reads `isDocked()` instead. False with no free clamp in range (a command the script had before stands, and the call still counts as speaking for `getScriptTimeout()`), on no ship, and when a command is not kept |
| `getApproach()` | the way in to the nearest free Docking Clamp on another vessel in range (64 blocks from the hull unless the server's `ship.dockingRange` says otherwise), as the pilot's docking mode shows it, or nil with none: `station` (the station's name, left out when it has none), `distance` (blocks from the hull to the cell in front of the clamp, 0 when touching), `closing` (blocks a second, negative when backing off), `drift` (`{ forward, right, up }`, blocks a second in the Helm's frame), `yaw` and `level` (degrees off the station's nearest quarter turn and off its up), `tolerance` (how many degrees each may be off), `powered` (the clamp has a redstone signal), `faceClear` (the cell in front of it is empty), `ready` (all of these: the clamp would take the vessel), `point` (`x`, `y`, `z`, the middle of that cell) and `refused` (`"misaligned"` or `"blocked"` when the clamp turned this vessel away in the last two seconds) |
| `getPosition()` | where the Helm is in the world now: `x`, `y`, `z` |
| `getGravity()` | the gravity at the Helm, where its vessel has carried it: the Cortex's `getGravity()` table (`{ x, y, z, value, sources }` in shares of normal gravity, each source `{ kind, from, x, y, z, value }`), with no Mag Boots, since no body is read; on a spinning vessel its own `spin` is a source. `nil` in a vessel's plot with no vessel loaded there |
| `getBlackHoles()` | the black holes found so far in the Helm's level, nearest first: a list of `{ x, y, z, kind, edge, reach, distance }`, the middle, the kind's id, the edge's radius, how far out it pulls and how far it is from the Helm, all in blocks. Empty where none are found (only deep space has them). In a ship's plot with the ship gone there is no `distance` and no set order. Space weather does not hide it |
| `getOrbit()` | the orbit of the Helm's vessel round the black hole that pulls it: the one the HUD's Orbital Computer readout and the pull name (the nearest black hole across the plane, if its pull reaches the vessel), or nil where none does or that black hole is not found. A table with that black hole's `x`, `y`, `z`, `kind`, `edge` and `reach` (as `getBlackHoles()` gives them) and, for the orbit the vessel would keep if nothing but the pull acted on it from now on (a thruster's push, or leaving the reach, changes it), `distance` from the middle, `speed`, `radialSpeed` (negative while it falls in), `circularSpeed` and `escapeSpeed` at that distance (the speed that, going straight out, just reaches the pull's `reach`, past which nothing pulls; 0 at its rim), `bound` (it comes round again: its farthest pass lies within the reach; going sideways it can be faster than `escapeSpeed` and still bound, and `bound` decides), `eccentricity` (0 a circle, 1 or more an orbit that leaves were the pull everywhere) and `periapsis`, the closest pass to the middle: compare it with `edge`. An orbit that would come round were the pull everywhere also has `semiMajorAxis`, `apoapsis`, the farthest pass, and `period`, the seconds a lap takes, even when that farthest pass is past the reach and it is not `bound` (so a script sees how far past); one that would leave even so has none of the three. And `standing`, where the server says the ship stands round its black hole: `"orbit"`, `"held"` (held still by a Station Anchor aboard) or `"none"`, the words the Helm's goggles use; judged once a second with a few seconds' patience (an orbit counts after it has held for `blackHoles.orbitEnterSeconds`, and stops after `orbitLeaveSeconds` out of it or at once when its closest pass dips under the edge), so it can lag the numbers above; left out until the server has judged the ship (its first look only notes it, so 1 to 2 seconds after it comes into the reach or loads) and for a Helm on no ship. Both count the reach since black holes Phase 5 (the owner's answer n1129d-bh5-reach; before, `bound` and `escapeSpeed` were the pull's as if it reached everywhere). Then where that stands against the black hole's bands (black holes Phase 5): `band`, the band the vessel is in now (`"inside"` its edge, `"inner"`, where hull blocks break, `"working"`, where a Matter Extractor works, `"outer"`, the rest of the pull's reach, or `"beyond"`; each band holds its outer side), the black hole's `innerBand` and `workingBand`, `periapsisMargin`, how far the closest pass lies outside the inner band (under 0 when it dips into it, so every pass breaks hull blocks), and `staysInReach`, true when its farthest pass lies within the reach (the same as `bound` now); the three distances also in edge radii, `innerBandR`, `workingBandR` and `periapsisMarginR`.  Blocks and blocks a second, in the world's frame, from the vessel's middle, as the pull takes it; a Helm not on a ship counts as still. Space weather does not hide it |
| `getWear()` | the condition of the Helm's vessel (block wear): how many of its blocks that wear are `whole`, `worn`, `damaged` and `failing`, how many `ghosts` it has (blocks broken off it that the Nanite Swarm or a repair drone can put back) and `missing`, those ghosts by block id (`{["void_reclaimer:hull_plating"]=2}`). Read from its loaded blocks at most once a second, so a script may ask every tick. Nil for a Helm on no vessel |
| `getCollisionWarning()` | what the vessel's look ahead sees, as its pilot's collision alarm reads it (crash damage PR 4), or nil when nothing is in the way or the vessel is no faster than `crash.safeSpeed` (5 blocks a second by default, too slow to break anything): `{ timeToImpact, closing, breakSpeed, willBreak, block }`, the seconds to impact at the speed it closes now, that speed and the speed that would break blocks, in blocks a second (the softer of the vessel's leading block and the one met), whether it closes faster than that, and the id of the block met. The look reaches 10 seconds ahead, 640 blocks at most, and as far as the level is loaded; it takes the obstacle as standing still |
| `getBalance()` | the balance of the Helm's vessel, as the HUD Link Mk II's balance view shows it, with no view or Mk II needed (`balance-cc`; docs/design/ui.md, "The balance view"): `ship` (Sable's id, as the Vessel Sensor's `scan()` gives it), `mass` (Sable's, the ship readouts' kg), `centre` (`{ x, y, z }`, the centre of mass in the ship's own blocks: the frame each thruster's `pos`, `at` and `push` are in), `centreWorld` (the same point in the world), `offCentreLimit` (0.5: a line that misses the centre by more is off centre), `thrusters` (a list, one per thruster aboard, ours and Create Propulsion's: `pos` (its block, whole numbers; a Propulsion multiblock's controller, the cube's lowest corner), `at` (where it pushes from: its block's middle, or a multiblock cube's middle), `push` (the unit way it pushes the ship), `force` (now, 0 when not firing) and `maxForce` (at full; 0 for a Propulsion thruster no Helm has learned yet), `miss` (blocks from the centre of mass to its whole push line, the arm it turns the ship by) and `offCentre` (`miss` over `offCentreLimit`: amber in the view)) and `combined` (a list, one per way some thruster pushes, in the order `down`, `up`, `north`, `south`, `west`, `east`: `way`, `at` (a point the combined line of every thruster pushing that way runs through, each weighed by its full force, all alike while none is learned), `maxForce` (their full forces summed), `miss` and `offCentre`: red in the view, the ship turns when it pushes that way). Nil for a Helm on no vessel and while Sable has no mass worked out for it. Runs on the server's thread |
| `getAutopilot()` | the script's command: `command` (`"faceDirection"`, `"faceVelocity"`, `"holdPosition"`, `"matchVelocity"` or `"approachDock"`) and `x`, `y`, `z` for a direction (a unit vector) and for a position (the spot); `serial`, the command's number: each new command the script gives takes the next number at this Helm, from 1, and the same computer giving the same name again keeps its own (the numbers start again when the Helm loads); for `"matchVelocity"` also `vessel`, the name of the vessel it keeps pace with, its own and not the Helm's match (`""` for one with no name; left out while it is out of range), for `"faceDirection"` and `"faceVelocity"` also `reached`: `true` when the nose is within 2 degrees of the way the command wants it, as of the Helm's last tick (left out until it has ticked since the command changed, and while a `faceVelocity` has no way to face), and for `"approachDock"` also `phase`: `"approaching"` (the clamp would not take the vessel yet and it is still on its way to the spot it waits at), `"waiting"` (at that spot, off a clamp that would not take it: no redstone signal, its face blocked, or not lined up) or `"closing"` (the clamp would take it, and it flies in to its face); the phase is left out until the Helm has ticked once after the command is given; nil with none |
| `getLastAutopilotEnd()` | how the last command ended, or nil when none has since the Helm loaded: `{ serial, command, reason, byScript }`, the number `getAutopilot().serial` gave it, its name, how it ended (`vr_autopilot_done`'s reasons) and whether the Helm's own script caused it. It is there after the command has gone, when `getAutopilot()` is nil, and it is not saved |
| `clearAutopilot()` | ends this computer's command: true if it had one. It keeps the Helm, its axes and its holds. A command also ends with the next command, `clearInput()`, a player taking the seat, a clamp taking the vessel, or the script's loss; giving a command counts as speaking for `getScriptTimeout()`, and a command must be renewed like any input (call `setDampener` or `setRcsLock`, or give it again: `holdPosition()` with no numbers then holds a new spot) |
| `setOnScriptLoss(mode)`, `getOnScriptLoss()` | what the Helm does when its script is lost: its computer shut down, moved, broken or cut off (the Helm looks once a second), or the script silent for longer than `getScriptTimeout()`: `"hold"`, the default, holds the vessel still as the parking hold would, until a player sits or a script speaks again (input, a hold setting or an autopilot command); `"coast"` leaves the Helm empty, so the engines stop and the vessel keeps its speed. Saved with the Helm. A vessel saved while a script flew it comes back as one that lost its script, and so does one a Docking Clamp took and let go |
| `isHoldingAfterScriptLoss()` | whether the Helm holds its vessel because its script was lost |
| `getScriptTimeout()` | the dead man's switch, in seconds (5 unless the server's `helmScriptTimeout` says otherwise; 0 when it is off): a script that sets nothing (`setInput`, `setDampener`, `setRcsLock`, or an autopilot command given or ended) for this long has lost the Helm, exactly as if its computer had gone, so a program that crashed or ended does not fly on. A script that only holds the vessel renews too: call `setDampener(true)` every few seconds |
| `listen()`, `stopListening()` | starts and ends this computer's events from the Helm's ship (see "Events" at the top). A computer that starts listening to the Helm of a ship a clamp already holds, and was not handed the dock's own `vr_docked`, is told `vr_docked_here` once |

Events, after `listen()`, for the ship the Helm is built into, for its own chair (a Helm on no ship hears only of its pilot and of black holes) and for its level's black holes:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_ship_hit` | how fast the two were closing, in blocks a second; the share of the stop this ship takes, 0 to 1 (1 against the world's blocks) | the ship meets the world's blocks or another ship at 1 block a second or more. Both ships' Helms are told |
| `vr_ship_crash` | how fast the first block was hit, in blocks a second; how many blocks the hit reached that tick (broken, or worn: a block that wears wears instead, block wear); how many of those wore a stage and stayed, so the reached count less this one is how many broke | a hit breaks or wears blocks of this ship. Once a tick, as the tick ends, however many blocks go |
| `vr_ship_closing` | the seconds to impact, or -1 when what was ahead is gone (or the vessel slowed to `crash.safeSpeed`); how fast the vessel closes on it, in blocks a second (0 when gone); whether that is fast enough to break blocks | the look ahead (`getCollisionWarning()`) changes: something comes into it or leaves it, it starts or stops being fast enough to break blocks, or, under 3 seconds, each whole second left. Looked at four times a second, only for a vessel with a Helm a computer listens to |
| `vr_ship_rested` | none | the ship, which was moving, has come to rest |
| `vr_ship_resumed` | none | the ship came back (its chunks loaded again) and was given the speeds it left with |
| `vr_pilot_seated` | the player's name | a player took this Helm's chair: the Helm flies by their keys, and a script's input is no longer kept. Told to this Helm only, on a ship or not |
| `vr_pilot_left` | the player's name | the player is gone from this Helm's chair (got up, logged out, died). A script that wants the Helm sets its input again |
| `vr_docked` | the name of the station that holds the ship (what `getDockedTo()` reads), or `""` for a station with none | a Docking Clamp has docked this Helm's ship, by redstone, a hand or a computer. Docking moves the Helm and its computer into the station and CC starts the computer again, so the event waits at the Helm for ten seconds for the first computer that calls `listen()` there, and is handed over once; a computer that asks later hears nothing, and reads `isDocked()` instead |
| `vr_undocked` | the name of the station it left, or `""` | the clamp has let this Helm's ship go, or was broken. Kept and handed over as `vr_docked` is, at the Helm of the new ship |
| `vr_hangar_parked` | the name of the ship or station that holds the pad, or `""` | a hangar pad has parked this Helm's ship. Kept and handed over as `vr_docked` is |
| `vr_hangar_left` | the name of the ship or station it left, or `""` | the pad has let this Helm's ship go. Kept and handed over as `vr_docked` is, at the Helm of the new ship |
| `vr_docked_here` | the name of the station that holds the ship, or `""`; the clamp's middle in the world as x, y and z | told to the one computer that starts listening (`listen()`) to a Helm whose ship a Docking Clamp already holds, when no `vr_docked` was kept for it: a script that starts docked, or too late for the dock's event, learns where it is without asking `isDocked()` and looking for the clamp. Once for each `listen()` that starts it |
| `vr_autopilot_done` | the command's name; how it ended | a command this Helm's script gave has ended, whatever ended it; every end is told once. The command's own end: `"matchVelocity"`, `"out_of_range"` when the vessel it kept pace with is too far off or gone; `"approachDock"`, `"refused"` when a cell the vessel would land in is taken, `"not_ready"` when it waited 30 seconds off a clamp that would not take it (no redstone signal, its face blocked, or the vessel not lined up) and `"out_of_range"` when its clamp is out of range, gone or took another vessel. Any command: `"cleared"` (the script ended it with `clearAutopilot()`, let go of the Helm with `clearInput()`, or the match `matchVelocity` kept pace with was ended by hand), `"replaced"` (a command of another name took its place, or another computer took the Helm), `"pilot"` (a player took the chair), `"script_lost"` (the Helm lost its script: its computer shut down, moved, broken or cut off, or silent past `helmScriptTimeout`) and `"docked"` (a clamp took the vessel, under any command). A `"docked"` end finds nobody listening, since the docked Helm's computer moved with it and started again: it is kept 10 seconds (200 ticks) at the Helm's new place in the station and handed, once, to the first computer that calls `listen()` there in time. A command of the same name given again by the same computer is no end: it goes on, with its new numbers. After its own end (`"not_ready"` among them), `"cleared"` by `clearAutopilot()` and `"pilot"` the script still has the Helm. More reasons may come: treat a word you do not know as an end. Not told for a command that goes with its Helm (the block broken or unloaded, or the vessel taken apart or split by something other than a clamp). Told to this Helm only, to every computer listening to it Two values follow the reason: the ended command's number (`getAutopilot().serial` read while it stood) and `byScript`, true when the Helm's own script caused the end (`"cleared"`, and a command that another command of the same script took the place of) and false for the rest (the world's ends, a pilot, a clamp, another computer taking the Helm, the script lost). A script that reads only the name and the reason reads what it always did. |
| `vr_black_hole_found` | the black hole's middle as x, y, z; its kind's id; how it was found (`"void_reclaimer:reached"` by a body within its pull, `"void_reclaimer:sensed"` by a Gravimeter, `"void_reclaimer:surveyed"` by a Survey Probe, `"void_reclaimer:decoded"` by a decoded log, `"void_reclaimer:command"` by the debug command; an addon may add its own, so treat a word you do not know as a find) | a black hole of the Helm's level is found for the first time. Told once for each black hole, only to the listening Helms of the vessel whose crew found it (seated at its Helm, standing on it or held in its frame); a Survey Probe's find goes to the vessel its owner is aboard when it lands; a find by a log, or by anyone aboard no vessel, is told to no Helm |
| `vr_orbit_entered` | the black hole's kind's id; its middle as x, y, z; the orbit's closest pass, farthest pass and lap, in blocks and seconds | the server judges the ship in orbit round that black hole (black holes Phase 5): bound, its closest pass outside the inner band and its farthest inside the reach, for `blackHoles.orbitEnterSeconds` in a row. The ship's own Helm is told. An unload, a restart or a server stop tells `vr_orbit_left` with `"removed"`, and `vr_orbit_entered` again once the ship is back and judged in orbit, so a script that counts orbits counts a ship's first, not how often it entered |
| `vr_orbit_left` | why: `"unbound"` (too fast to come round), `"inner_band"` (its closest pass dips into the inner band, where hull blocks break; at once under the edge), `"leaves_reach"` (its farthest pass is past the reach, or it left the reach or came into another black hole's pull), `"held"` (a Station Anchor aboard took hold of it), `"crossed"` (it crossed the edge and was taken) or `"removed"` (unloaded or removed, or black holes switched off); then as `vr_orbit_entered`, a farthest pass and lap that are infinite as nil | the orbit `vr_orbit_entered` told has ended, judged so for `blackHoles.orbitLeaveSeconds` in a row unless said otherwise. Told once for each `vr_orbit_entered` |
| `vr_ship_caught_up` | where the ship woke as x, y, z; where it was moved to as x, y, z; the seconds of its orbit it was moved on by | the ship woke in a black hole's reach after time away and was moved on along its orbit as if it had flown on (config `ships.catchUpOrbits`, black holes Phase 5). Told after the move, to each Helm of the ship; not told when it stays where it woke, or when its path crossed the edge. The ship has only just woken, so each Helm keeps it for 10 seconds for a computer that is still starting: call `listen()` early in `startup`. |

```lua
-- Sounds a redstone alarm when the ship is hit hard.
local helm = peripheral.find("void_reclaimer:helm")
helm.listen()
while true do
  local event, side, speed = os.pullEvent()
  if event == "vr_ship_crash" or (event == "vr_ship_hit" and speed > 5) then
    redstone.setOutput("top", true) sleep(2) redstone.setOutput("top", false)
  end
end
```

### The `dock` program
Every computer has `dock` in its ROM (`/rom/programs/dock.lua`; `help dock` explains it). Run on a computer aboard a vessel, beside the Helm or on a wired modem, with nobody at the Helm, it gives `approachDock()`, shows once a second how far out the vessel is and what the clamp waits for, and says in words how the command ended. Ctrl+T stops it with `clearAutopilot()`: the Helm stops the drift, then does what `getOnScriptLoss()` says once `getScriptTimeout()` passes. It speaks for the Helm with `setDampener(true)`, and only while `hasControl()`, so it never takes the Helm back from a pilot or another computer. If the event for the end is lost (CC drops one that lands while the program waits on a call to the Helm), the program reads it from `getLastAutopilotEnd()` on its next second, by the command's `serial`, so it does not show a stale status until Ctrl+T. Docking starts the computer again, so the program ends there; `dock` again says where the vessel is docked. To make your own from it, `copy /rom/programs/dock.lua mydock.lua`: the ROM is read-only.

### The `survey` and `vessels` programs
Every computer has these in its ROM too (`/rom/programs/survey.lua` and `vessels.lua`; `help survey` and `help vessels`). **`survey [word]`** runs beside a Survey Scanner (or on a turtle that carries an Ore Prospector) and lists what `scan()` returns, nearest first, as `block x y z away` (offsets are blocks east, up and south of the scanner; a word keeps only the blocks with it in their name: `survey iron`). **`vessels`** runs beside a Vessel Sensor and lists each contact: its name (or id), how far away, where it lies, its speed in blocks a second and its mass, and for a station what is docked at its clamps (`, docked: Tug`). Both page their output with `textutils.pagedPrint`, find their peripheral by type (so a wired modem works), and print what is missing instead of failing; `survey` also says why a scan was refused (`survey: Out of fuel` on a Prospecting Turtle with too little, `survey: Cooling down: 9.5 s left` on a Survey Scanner run again too soon, and `vessels: Out of power: a scan takes 200 FE, 0 stored` when a Vessel Sensor refused). `ShippedProgramsTest` reads them against the peripherals' sources, so a renamed function or table key breaks the build; `CCProgramGameTests.theSurveyAndVesselsProgramsAreInTheRom` checks CC mounts them.

### The `mine` program
`mine [word] [count] [north|east|south|west]` (`/rom/programs/mine.lua`; `help mine`) is the dead-reckoning miner of the CC track (the owner's answer of 2026-11-14): on a turtle with an Ore Prospector on one side and a drill or pickaxe on the other it scans, walks the shortest way to the nearest ore (digging whatever is in the way), digs that ore from the next cell, scans again for the next, and comes home when it has dug `count` blocks (8 if none is given), when no more ore is in reach, when its last slot is taken, when it meets something it cannot break, or when the fuel left would only just get it home. A word keeps it to ore with that word in its name (`mine iron`). A turtle has no GPS in the void, so the program keeps its own position: every step is counted from where it began (in the turtle's own axes: ahead, right, up), a step and its undoing cancel, and the way home is the steps still counted, so it is always a way the turtle has been through. The prospector's offsets are in world axes (east, up, south), so the turtle must know which way it faces: the prospector says it (`getFacing()`, the owner's answer of 2026-11-16, "as recommended"), and that wins over a word typed (the turtle says so when they differ); where it names none (a vessel turned off every compass way) say it (`mine iron north`), or leave it out and the program takes one step (never into a block the prospector marks as ore) and scans again, and the way every ore moved gives the compass. Fuel is counted as `last-burn` counts it: before each step it keeps back what the way home would cost, a scan's cost is the prospector's `getScanFuel()`, and a dig's cost on a Drilling Turtle is learned from the first dig (until then 8 is held back for it); the dig of an ore is made only if what is left still brings the turtle home, and a turtle with too little fuel for the nearest ore does not set out (`Did not set out: there is not fuel enough to go and come back.`). Before the dig it inspects the block: if it is not the ore the count said (the heading was told wrongly, or someone else took it), the ore is left, and a second miss in a row ends the run (`the ore was not where it should be`). It ends with what it dug (`Dug 3 blocks (2 iron_ore, 1 copper_ore) and turned for home: ...`) and `Back where it started, with 980 of fuel left.`. `MineProgramTest` runs it on CC's own Lua VM in a stand-in world (a turtle that moves, digs and burns fuel, a prospector that gives the nearest of each ore): every facing and ore place, the fuel at every level from 0 to 90 with a dig costing 0, 1 and 3 (the turtle always ends where it began), a wrong compass, an unbreakable block, a full bag, a turtle with no tool, no prospector or no fuel need.

### The `vr` command
`vr` (`/rom/programs/vr.lua`; `help vr`) gathers the mod's programs under one name: `vr survey iron` is `survey iron`, `vr vessels` is `vessels`, `vr dock` is `dock`, `vr mine iron` is `mine iron`, `vr here` is `here`, `vr goto 100 80 -250` is `goto 100 80 -250` and `vr intercept` is `intercept`, with every word after the command handed on as it was typed. `vr` alone, or `vr help`, lists the commands; a name it does not have is said (`vr: no command "x".`) and the list follows. It runs the ROM's own copy of each (`/rom/programs/survey.lua`), so a file of the same name in the computer's folder is not run in its place; the old names stay programs of their own. `ShippedProgramsTest` checks that every command `vr` names is a program in the ROM with its own help page.

`status` (`/rom/programs/status.lua`; `help status`; also `vr status`) is for a pocket computer fitted with a Cortex (see "Cortex Pocket Computer"): it prints in one paged text what the Cortex reads of the body that holds the computer: energy and `LOW POWER`, dust by kind (sorted by id), the place (`At nowhere in the world` in a vessel's plot with no vessel loaded), the cloud's kind and thickness or `Cloud none`, and the body's size, scale, mass against its budget (`OVERLOADED`), core mark, health, top speed and acceleration. With no Cortex it says so (`No Cortex found. Fit a Cortex to this pocket computer.`), and so it does when no body holds the computer (`status: no body holds this computer.`). `ShippedProgramsTest` checks that the program finds the Cortex by its real type, calls only what it offers and reads only the keys each table has; `LuaProgramsTest` runs it on CC's Lua VM against a stand-in Cortex.

`here` (`/rom/programs/here.lua`; `help here`; also `vr here`; `n1116z-ap-vr-here`) says where the computer stands, in one paged text, from the Helm beside it, the Cortex of the pocket computer a body holds, or both. With a Helm: `Vessel <name>` (`with no name` when it has none; `, docked` and `to <station>` when a clamp holds it, or `Helm on no ship` when the Helm is built into none), `At x y z` (`At nowhere in the world` in a vessel's plot with no vessel loaded), the compass `Heading` of the nose and how far above or below level it points, the `Speed`, and the nearest black hole found (`Black hole <kind>, <n> blocks away`, `, it pulls here` inside its reach, `Black hole none found`). With a Cortex that a body holds, the cloud (`Cloud <kind>, <n>% thick` or `Cloud none`) and, with no Helm, the place. The place is the Helm's when there is one. With neither it says so (`No Helm or Cortex found. ...`), and so a Cortex no body holds counts as none. `ShippedProgramsTest` checks that the program finds both by their real types, calls only what each offers and reads only the keys their tables have; `LuaProgramsTest` runs it on CC's Lua VM against stand-ins.

`goto` (`/rom/programs/goto.lua`; `help goto`; also `vr goto x y z`; n1214w-idea-vr-goto-intercept) flies the vessel to a spot in the world with the Helm's `holdPosition(x, y, z)`, from a computer aboard beside the Helm or on a wired modem, with nobody at the Helm and no clamp holding the vessel. Anything but three numbers prints `Usage: goto <x> <y> <z>`. It listens, shows one status line (`4.0 blocks to go, at 2.0 blocks a second`), renews the command each second with `setDampener(true)` while it has control, and ends with `There: within half a block of the spot.` once the Helm is within 0.5 blocks of the spot and slower than 0.1 blocks a second (the ships guide's numbers), the hold left standing until the Helm finds the script silent. It ends on the hold's own end too (`vr_autopilot_done` for its `serial`, or `getLastAutopilotEnd()` when the event was lost), saying why, and Ctrl+T clears the command. It does not change `setOnScriptLoss`. `LuaProgramsTest` runs it on CC's Lua VM against a stand-in Helm; `CCRealComputerGameTests` runs `vr goto` on a real computer aboard a real vessel and sees it arrive.

`intercept` (`/rom/programs/intercept.lua`; `help intercept`; also `vr intercept`; n1214w-idea-vr-goto-intercept) scans with a Vessel Sensor aboard, takes the nearest contact, casts one ray to it (`range`) and stops if a block that is not that vessel's is in the way, then turns the nose to it with `faceDirection` until `getAutopilot().reached`, and keeps pace with `matchVelocity()` (the nearest vessel in range, which `getAutopilot().vessel` names) until that command ends, saying how (`It is out of range now, or gone.`). It takes no words (`Usage: intercept`); a sensor out of power says the sensor's own error. `LuaProgramsTest` runs it against stand-ins; `CCRealComputerGameTests` runs it on a real computer aboard a real vessel beside a real sensor.

### The `vr` library
`require "vr"` (`/rom/modules/main/vr.lua`, mounted from the mod's `data/computercraft/lua/rom/modules/main/vr.lua`) gives a program the small helpers the found scripts each copy: `vr.plural(n, word)` (`3 seconds`, `1 store`), `vr.group(n)` (a number rounded and grouped in thousands, `1,234,567`), `vr.howLong(seconds)` (`45 seconds` under a minute, whole minutes beyond: `2 minutes`) and `vr.percent(part, whole)` (`25%`, or nil when the whole is nothing). It is read-only, being in the ROM, so a program that wants a change copies the function it needs. Only `bridge` calls it; the other found scripts keep their own copies, each a file you can read whole and copy to any computer. `LuaProgramsTest` runs it on CC's Lua VM and `FoundScriptsShippedTest` checks that every `vr.` call in `bridge` is a function the module has; `CCRealComputerGameTests` (the `bridge` test) shows a real computer finds it.

### The `assist` program
`assist` (`/rom/programs/assist.lua`; `help assist`; also `vr assist`; rows `n1214j-assist-*`) talks with the computer's maintenance daemon: a language model, reached over CC's `http` with the player's own key (`assist key`, kept in the setting `assist.key`), that helps write and fix programs for the computer and the blocks on it. It speaks in short log lines as the computer's label, or `unit` and its id. Each request sends the player's words, the computer's name and the reference `help vr/index` (cached, first in the system prompt), at low effort and with no sampling settings; it asks once before anything is sent (`assist.told`) and keeps the conversation, the model's blocks unchanged, in `/.assist/session.json` until `assist new`. `assist model haiku|sonnet` picks the model (`assist.model`); Sonnet's requests ask the service to retry a declined one elsewhere. It has seven tools (`list_peripherals`, `read_docs` for one page of `help vr/`, `list_files`, `read_file` up to 12,000 characters, `write_file`, which asks the player before it replaces a file or writes a startup file, and `check`, which compiles a file without running it, and `run_program`, which runs a shell command only after the player's yes, for at most the seconds asked (10 unless given, 60 at most), on the screen as ever, and hands back the lines it left there and how it ended: `ended`, `ended with an error` or `stopped after Ns`, what it told a block to do going on); `.settings` and `.settings` and `/.assist` are out of its reach. A turn takes at most 8 tool rounds, each shown as a grey log line, and is kept only once it ends (a failed request drops it whole, as a kept tool call with no result would be refused). Each turn ends with a line of token counts, never prices, and a request past 100K tokens says it costs more. The logic is the module `vr.assist` (`/rom/modules/main/vr/assist.lua`: a program's `require` looks beside the program first, where `assist` is the program itself). `AssistProgramTest` runs it on CC's Lua VM with CC's own `textutils` and a stand-in `http`; `CCRealComputerGameTests` runs it with no key on a real computer.

## Station Core (`StationPeripheral`)
What a player can do at the core by hand.

| Function | Returns |
|---|---|
| `getName()` | the station's name |
| `setName(name)` | renames the station (empty restores the default; cut at 32 characters; an addon may refuse it, `BlockRenameEvent`) |
| `isAssembled()` | whether the core is built into an assembled station (a Sable ship) |
| `assemble()` | assembles the connected blocks into a station: `assembled`, `already_assembled`, `nothing`, `too_big` or `failed` |
| `disassemble()` | sets the station down as blocks: `disassembled`, `not_assembled`, `not_level`, `blocked`, `docked` (a clamp holds a ship), `outside_world`, `nothing` or `failed` |
| `getPosition()` | `{ x, y, z }` where the core is in the world right now |
| `getFilledSlots()` | how many of the station chest's slots hold something |
| `getChestSize()` | how many slots of the station's chest are open now (`station.coreChestSlots`, one more for each `station.coreChestBlocksPerSlot` blocks of station, up to `station.coreChestMaxSlots`) |
| `getBuilder()` | the name of the player who built the station (placed its heart; a player not online shows by the name the server last saw, or by id), or `nil` when it has no builder (a machine placed it, and every player sees its marker) |
| `sharedWith()` | the names of the players its builder shared its HUD marker with, in the order they were added; any computer may read it (a player not online shows by the name the server last saw, or by id) |
| `share(name)` | shows the station's HUD marker to the player called `name` (case ignored) too, as its builder can at its screen; `false` when they already see it (on the list, or its builder). Errors for a station with no builder (every player sees its marker) or a player not online now (a name is never looked up beyond the players online). Only the marker: the station's perks, screens and drone charging are the same for every player (`station-share-list`, the owner's answers of 2026-12-14). Only a computer the station's builder or an operator placed may call it (see "Who placed a computer", after the Station Anchor); any other gets the error "Only a computer the station's builder or an operator placed can change who sees its marker" |
| `unshare(name)` | takes the player called `name` off the list, online or not; `false` when they were not on it, an error when no player online or on the list has that name; only from a computer the station's builder or an operator placed, as `share` |

CC: Tweaked's own inventory methods work on the core too (`size()`, `getItemDetail()`, `pushItems()`, `pullItems()`). `list()` is CC's own and gives what the chest holds, slot number to `{ name, count }`, empty slots left out (the Core has no `list` of its own: it was never reached, `t1118a-core-own-list-shadowed`), and `size()` is every slot the chest can ever have, 512 (`CCRealComputerGameTests`, `docs/progress/core-list-gt.md`), most of them closed on a small station: a script that fills slot by slot should stop at `getChestSize()`, since a closed slot takes nothing.
| `preview()` | what sneak-use would do now, changing nothing: `{ action, blocks, limit, problem, count }`; `action` is `assemble` or `set_down`, `problem` is `none` or what `assemble()`/`disassemble()` would return, `count` the blocks that are the problem (or the degrees off level for `not_level`) |
| `getDronesCharging()` | how many Helper Drones are close enough to charge from this core |

## Block names (`BlockLabelPeripheral`)
On every block that owns its name (`api.control.NamedBlock`): the Station Core, the Station Anchor and the Backup Core, and an addon's block that implements it. It is bound to that interface only, never to block entities at large, which would put a peripheral on every block of the game. Both go through `control/BlockNames`, the one path every rename takes, so the name is cleaned as any rename is and `BlockRenameEvent` may refuse it. A station has both pairs: `getName`/`setName` is the station's name, and `getLabel`/`setLabel` the same name through the generic path.

| Function | Returns |
|---|---|
| `getLabel()` | the block's name: its given name, or its default (a station's own, a Backup Core's "Core N") |
| `setLabel(name)` | renames the block, the name cleaned (control characters out, stripped); empty restores the default; a name over 32 characters is an error ("A name is at most 32 characters") and changes nothing. Returns `false` when an addon refused the rename (`BlockRenameEvent`), else `true`. A Backup Core is never renamed by a computer (only its owner renames it, at its screen): `setLabel` on one returns `false` and changes nothing |

## Block settings (`ControlSettingsPeripheral`)
On every block with a registered Control Panel setting (`void_reclaimer:control_setting`): the Gravity Generator, the Artificial Mass and the Station Anchor, and any block an addon registers a setting for, other mods' blocks included (the owner's answer `n1203g-cp2-cc-settings`). It is bound only to such blocks (a block entity with no setting gets no peripheral from it), never to block entities at large. Its type is an additional one, so a block keeps its own peripheral's type and is still found by `peripheral.find("void_reclaimer:control_settings")`. A write goes through `control/Controls.apply`, the one checked way a Control Panel row writes too: the same checks, the same snapping, and the same `ControlSettingEvent`, which an addon may cancel or change (a computer writes as no player).

| Function | Returns |
|---|---|
| `getSettings()` | the settings the block's Control Panel row shows now, in the row's order, as a list of `{ id, kind, value, display, active }`: `kind` is `"toggle"` (a boolean `value`), `"choice"` (an option id, with `options`, the ids it may be) or `"slider"` (a number, with `min`, `max` and `step`, the range read now); `display` is the row's words for the value; `active` is false for a setting greyed now, which `setSetting` refuses. A setting the row leaves off now is not listed (a Gravity Generator's box sides while its field is a sphere) |
| `setSetting(id, value)` | sets the setting `id` (a bare id is `void_reclaimer:`'s) to `value`: a boolean for a toggle, an option id for a choice (as `options` names it), a number for a slider, which is snapped to the nearest step and kept between `min` and `max`. Returns `true` and the value set (what the block's own setter kept, which may differ), or `false` and why nothing was written: `"gone"` (the block was removed), `"unknown"` (no setting has that id, or it is not an id), `"wrong_block"` (the setting is for another block), `"hidden"`, `"inactive"`, `"wrong_kind"` (the value is not the setting's kind, `nil` included), `"not_finite"` (NaN or infinity), `"no_range"` (the block's range is not one), `"not_offered"` (an option the choice does not have) or `"cancelled"` (an addon refused it) |

## Station Anchor (`StationAnchorPeripheral`)
What a player can do at the anchor by hand.

| Function | Returns |
|---|---|
| `getName()` | the station's name |
| `setName(name)` | renames the station (empty restores the default; cut at 32 characters; an addon may refuse it, `BlockRenameEvent`) |
| `isAssembled()` | whether the anchor is built into an assembled station (a Sable ship) |
| `assemble()` | assembles the connected blocks into a station, as at a Station Core: `assembled`, `already_assembled`, `nothing`, `too_big` or `failed` |
| `disassemble()` | sets the station down as blocks, as at a Station Core: `disassembled`, `not_assembled`, `not_level`, `blocked`, `docked`, `outside_world`, `nothing` or `failed` |
| `getMaxBlocks()` | the most blocks it assembles into one station (`station.anchorMaxBlocks`, 2,000) |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in its reserve, and the most it holds (`station.anchorFeBuffer`) |
| `getEnergyUse()` | Forge Energy it uses each tick it holds its station as it is now; a stop costs more, by the energy of the motion |
| `getHoldCost()` | Forge Energy a tick holding its station has cost beyond `getEnergyUse()` over the last second: the stops its Anchors paid for (a hit, a black hole's pull, a steady push), exact, with its fraction (the Anchor's screen and goggles round it up); 0 while nothing pushes it or it holds no station |
| `getTimeLeft()` | whole seconds its reserve lasts at its upkeep and what holding has cost of late, as its low-reserve warning counts them; -1 while nothing drains it |
| `getHold()`, `setHold(hold)` | its switch: `true` holds the station still while there is charge, `false` lets it drift |
| `isHolding()` | whether it holds its station still right now: assembled, switched to hold and with charge |
| `getChestSize()` | how many slots of its chest are open now (`station.anchorChestSlots`, one more for each `station.anchorChestBlocksPerSlot` blocks of station, up to `station.anchorChestMaxSlots`) |
| `getBuilder()` | the name of the player who built the station (placed its heart; a player not online shows by the name the server last saw, or by id), or `nil` when it has no builder (a machine placed it, and every player sees its marker) |
| `sharedWith()` | the names of the players its builder shared its HUD marker with, in the order they were added; any computer may read it (a player not online shows by the name the server last saw, or by id) |
| `share(name)` | shows the station's HUD marker to the player called `name` (case ignored) too, as its builder can at its screen; `false` when they already see it (on the list, or its builder). Errors for a station with no builder (every player sees its marker) or a player not online now (a name is never looked up beyond the players online). Only the marker: the station's perks, screens and drone charging are the same for every player (`station-share-list`, the owner's answers of 2026-12-14). Only a computer the station's builder or an operator placed may call it (see "Who placed a computer", after the Station Anchor); any other gets the error "Only a computer the station's builder or an operator placed can change who sees its marker" |
| `unshare(name)` | takes the player called `name` off the list, online or not; `false` when they were not on it, an error when no player online or on the list has that name; only from a computer the station's builder or an operator placed, as `share` |
| `preview()` | what sneak-use would do now, changing nothing, as at a Station Core |
| `getPosition()` | `{ x, y, z }` where the anchor is in the world right now |

### Who placed a computer
`share` and `unshare` on a Station Core or Station Anchor work only from a computer its builder placed, or one an operator placed (permission level 2 by the server's operator list, read when the computer calls, so an operator's computer works while the operator is offline and stops once they are no longer one; the owner's answers `n1214e-q-cc-share-who` and `n1214e-q-cc-placer-kinds`). `sharedWith()` and `getBuilder()` work from any computer. Who counts as a computer's placer:

- a Computer or Advanced Computer (or a Command Computer): the player who placed its block by hand. A machine (a Deployer, any fake player) placing it records nobody. A computer placed before this rule came in (2026-12-14) counts as nobody until it is broken and placed again.
- a Turtle: whoever CC: Tweaked itself recorded as placing it, but only when that player placed it by hand. A turtle a machine placed (a Deployer, another turtle, any fake player) is nobody's, even though CC records the machine's player as its owner, until a player places it by hand again. Moving keeps it as it was.
- a Pocket Computer: the player holding it.
- several running computers with one id (a copy): someone only when all of them have the same placer.

Only station sharing and the `display` API (below) ask who placed a computer; every other peripheral works from any computer (`n1214e-q-cc-placer-wider`, later).

CC: Tweaked's own inventory methods work on the anchor too (`size()`, `getItemDetail()`, `pushItems()`, `pullItems()`). A real computer lists the types `void_reclaimer:station_anchor`, then `inventory`, `energy_storage` and `void_reclaimer:control_settings` (its Hold setting, "Block settings") in no set order, and `list()` is CC's own (the anchor has none of its own, as the Core has none): it gives `{ name, count }` per slot, empty slots left out, and `size()` is every slot the chest can ever have, 128 (`CCRealComputerGameTests`, `docs/progress/anchor-list-gt.md`), most of them closed on a small station: a script that fills slot by slot should stop at `getChestSize()`, since a closed slot takes nothing. CC's `list()` does give what a closed slot still holds from when the station was bigger, in the slot it sits in.

## Asteroid Tug (`AsteroidTugPeripheral`)
What sneak-use and redstone do.

| Function | Returns |
|---|---|
| `isHolding()` | whether the tug holds a rock |
| `isHeldFast()` | whether the held rock is held fast now: `false` while the rock is not loaded, until the tug holds it again |
| `getHeldBlocks()` | how many blocks the held rock had when grabbed, or `0` |
| `getStatus()` | what the tug last did or found: `idle`, `not_on_ship`, `no_rock`, `too_big`, `refused` (a listener of `RockTowEvent.Grab` kept it from taking the rock), `holding`, `released`, `anchored` (a Docking Clamp took the held rock into its station, so the tug let it go), `empty`, `lost` (the rock drifted off while one of them was not loaded, or its ship was removed for good), `failed` |
| `grab()` | grabs the rock touching the tug's face, up to `asteroids.tugMostBlocks` blocks; returns the status |
| `release()` | lets the held rock go, drifting as it was; returns the status |

```lua
-- Grabs whatever rock the tug touches, and says how big it was.
local tug = peripheral.find("void_reclaimer:asteroid_tug")
local status = tug.grab()
print(status == "holding" and ("Holding " .. tug.getHeldBlocks() .. " blocks") or status)
```

## Mag Clamp (`MagClampPeripheral`)
What redstone does, and what it holds.

| Function | Returns |
|---|---|
| `isOn()` | whether the clamp is on: turned on by a computer, or by redstone |
| `getComputerOn()`, `setOn(on)` | whether a computer turned it on; turns it on or off from the computer (saved). It locks or lets go at its next look, within a quarter of a second |
| `isLocked()` | whether the clamp holds a ship |
| `isHeldFast()` | whether the held ship is held fast now: `false` while it is not loaded, until the clamp holds it again |
| `isPulling()` | whether the clamp is pulling another ship in, one whose solid block lies in front of its face within reach (config `magClamp.range`, 4 blocks) |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy stored, and how much it holds: the pull takes config `magClamp.pullFePerTick` (10) each tick it pulls; holding takes none |
| `getStatus()` | what the clamp last did or found: `idle`, `not_on_ship`, `nothing_there` (no other ship's solid block in front of its face within reach), `pulling`, `no_energy` (a ship to pull, but too little energy), `stalled` (the pull brought it no closer for 5 seconds: it stops and pays nothing until turned off and on), `locked`, `released`, `lost` (the held ship drifted off while one of them was not loaded, or was removed for good), `failed`, `refused` (an addon or a datapack's script kept it from locking on: `MagClampEvent.Lock` cancelled) |
| `listen()`, `stopListening()` | starts and ends this computer's events from the clamp (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_mag_locked` | the held vessel's id, as text (`"<uuid>"`) | the clamp holds a vessel: the joint is made. Told once per lock: not for a lock an addon refused, nor a look at a clamp already holding, nor a hold made again after a load |
| `vr_mag_let_go` | why: `"released"` (turned off) or `"lost"` (the vessel drifted off while one of them was not loaded, was removed for good, or the clamp was carried to another level); then the vessel's id | the clamp has let its vessel go, which drifts on as it was. A broken clamp lets go too, with no computer left to tell |

```lua
-- Waits for the clamp to catch something, then says what let go of it.
local clamp = peripheral.find("void_reclaimer:mag_clamp")
clamp.listen()
clamp.setOn(true)
local _, _, vessel = os.pullEvent("vr_mag_locked")
print("Holding " .. vessel)
local _, _, why = os.pullEvent("vr_mag_let_go")
print("Let go: " .. why)
```

```lua
-- Locks the clamp, and says whether it caught anything.
local clamp = peripheral.find("void_reclaimer:mag_clamp")
clamp.setOn(true)
sleep(0.5)
while clamp.isPulling() do sleep(0.25) end
print(clamp.isLocked() and "Locked on" or clamp.getStatus())
```

## Docking Clamp (`DockingClampPeripheral`)
What sneak-use and redstone do. A **Docking Collar** has the same functions and events, at the piece of its ring with the brass box; `getStatus()` is `failed` while a piece of the ring is missing, and `release()` at a collar docked to another collar lets go whichever of the two holds.

| Function | Returns |
|---|---|
| `isDocked()` | whether a ship is docked |
| `getDockedName()` | the docked ship's name, or `""` |
| `getStatus()` | what the clamp last did or found: `idle`, `not_on_ship`, `no_visitor`, `misaligned`, `blocked`, `docked`, `kept` (a rock kept a ship), `released`, `empty`, `lost` (a kept rock drifted off while not loaded, or its ship was removed for good), `failed` |
| `dock()` | docks the ship touching the clamp's face, or keeps a rock there a ship when `getKeepRocks()`; returns the status |
| `release()` | lets the docked ship, or the kept rock, go; returns the status. On a powered clamp it stays let go: the power takes no ship again until it goes off and on, or nothing touches the face (2026-12-13) |
| `getKeepRocks()`, `setKeepRocks(keep)` | whether a loose rock at the face (one a tug towed or let go, or a piece that broke off) is kept a ship, held fast as it lies at any angle, rather than docked as blocks; a vessel docks as blocks either way. Off at first, saved; a use with an empty hand changes it too. A change is for the next rock |
| `getFilling()` | what a pipe at the clamp fills aboard the docked ship, as a table, or `nil` with none docked: `state` (`stopped` by a computer, `idle`, `filling`, `full`, `no_tank` when no tank aboard takes the fluid; set to unload, `unloading` or `empty`), `name` (the last fluid pushed in, or taken out, since this ship docked, left out before there was one) and for dust `dust` (its kind), `rate` (millibuckets a second going across), `amount` and `capacity` (millibuckets of that fluid aboard, and the room of the tanks that hold it or would take it); and `power`, a table of what a cable there charges: `state` (`stopped`, `idle`, `charging`, `full`, `no_battery` when nothing aboard takes any; set to unload, `unloading` or `empty`), `rate` (Forge Energy a second going across), `amount` and `capacity` (Forge Energy aboard, and the room for it, in the batteries and other blocks it charges; set to unload, in the batteries alone) |
| `isFillOn()`, `setFillOn(on)` | whether a pipe may fill the docked ship's tanks and a cable charge its batteries. On at first; off, it takes no fluid and no power, from this ship to the next, until it is set on again. Saved |
| `isUnloading()`, `setUnloading(on)` | whether it unloads the docked ship: a pipe then takes out of its tanks and a cable out of its batteries, and neither puts any in. Off at first; it stays as set, from this ship to the next. A wrench used on the block does the same. A Crafts & Additions connector already at the block keeps its mode: wrench it to Pull. Saved |
| `getKeptBlocks()` | how many blocks the rock kept a ship has, or 0. A kept rock is not docked: `isDocked()` is false and no `vr_docked` is told |
| `listen()`, `stopListening()` | starts and ends this computer's events from the clamp (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_docked` | the ship's name, or `""` for a ship never named | the clamp has docked a ship, by redstone, a hand or a computer. The docked ship's own Helm is told too, with the station's name (the Helm's events above) |
| `vr_undocked` | the ship's name, or `""` | the clamp has let its ship go. A clamp that is broken lets its ship go too, but has no computer left to tell |
| `vr_rock_kept` | how many blocks the rock has | the clamp, set to keep rocks, has taken one as a ship (not docked: no `vr_docked`) |
| `vr_rock_let_go` | why: `"released"` (redstone, a hand or a computer) or `"lost"` (the rock's ship was removed, or drifted off while unloaded) | the clamp has let its kept rock go, which stays a ship. A broken clamp lets go too, with no computer left to tell |

```lua
-- Greets each ship that docks, on a monitor.
local clamp = peripheral.find("void_reclaimer:docking_clamp")
local screen = peripheral.find("monitor")
clamp.listen()
while true do
  local event, side, name = os.pullEvent()
  if event == "vr_docked" then
    screen.clear() screen.setCursorPos(1, 1) screen.write("Docked: " .. (name ~= "" and name or "a ship"))
  elseif event == "vr_undocked" then
    screen.clear()
  end
end
```

## Hangar Cradle (`HangarCradlePeripheral`)
Any cradle of a pad answers for the whole pad.

| Function | Returns |
|---|---|
| `getStatus()` | what the pad does: `empty`, `drawing` (a ship is on its way in), `parked`, `leaving` (a ship it let go has not left it yet), `off`; why it is no pad: `not_on_ship`, `uneven` (not a full rectangle), `oversize`; or why it does not take the ship over it: `station`, `held` (by a clamp, a tug, a rope and the like), `too_big`, `too_fast`, `askew`, `blocked` |
| `isParked()` | whether a ship is parked |
| `getShipName()` | the name of the ship parked, or of the one on its way in, or `""` |
| `getPadSize()` | `{ long, short }`: the pad's two sides, in blocks |
| `release()` | lets the parked ship go, with a push off the pad; returns `leaving`, `empty` with none parked, or `failed`. The pad takes no ship again until that one has left it |
| `getFilling()` | what a pipe at any cradle of the pad fills aboard the parked ship, as a table, or `nil` with none parked: `state` (`stopped` by a computer, `idle`, `filling`, `full`, `no_tank` when no tank aboard takes the fluid; set to unload, `unloading` or `empty`), `name` (the last fluid pushed in, or taken out, since this ship parked, left out before there was one) and for dust `dust` (its kind), `rate` (millibuckets a second going across), `amount` and `capacity` (millibuckets of that fluid aboard, and the room of the tanks that hold it or would take it); and `power`, a table of what a cable there charges: `state` (`stopped`, `idle`, `charging`, `full`, `no_battery` when nothing aboard takes any; set to unload, `unloading` or `empty`), `rate` (Forge Energy a second going across), `amount` and `capacity` (Forge Energy aboard, and the room for it, in the batteries and other blocks it charges; set to unload, in the batteries alone) |
| `isFillOn()`, `setFillOn(on)` | whether a pipe may fill the parked ship's tanks and a cable charge its batteries. On at first; off, it takes no fluid and no power, from this ship to the next, until it is set on again. Saved |
| `isUnloading()`, `setUnloading(on)` | whether it unloads the parked ship: a pipe then takes out of its tanks and a cable out of its batteries, and neither puts any in. Off at first; it stays as set, from this ship to the next. A wrench used on the block does the same. A Crafts & Additions connector already at the block keeps its mode: wrench it to Pull. Saved |
| `isOn()`, `setOn(on)` | whether the pad takes ships: neither switched off nor powered. `setOn` is what sneak-use does; a redstone signal at any cradle keeps the pad off either way. A ship parked stays parked while the pad is off, and can be let go |
| `listen()`, `stopListening()` | starts and ends this computer's events from the pad (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_hangar_parked` | the ship's name, or `""` for a ship never named | the pad has parked a ship. The parked ship's own Helm is told too, with the station's or carrier's name (the Helm's events above): the clamp's two events are not told |
| `vr_hangar_left` | the ship's name, or `""` | the pad has let its ship go: a computer, a hand, its pilot, or a broken cradle |

```lua
-- Opens the bay's doors (redstone on the computer's back) while a ship comes or goes.
local pad = peripheral.find("void_reclaimer:hangar_cradle")
while true do
  local status = pad.getStatus()
  rs.setOutput("back", status == "drawing" or status == "leaving")
  sleep(0.5)
end
```

## Repair Bay (`RepairBayPeripheral`)
Whether the bay is formed, and why not; what it does with the vessel inside, and what its repairs lack. A formed bay holding a vessel puts back its ghosts and mends its cracks, 8 blocks a second, paid from the storage and Dust Tanks beside it (or on its Storage Link Cable) and with Forge Energy: 200 FE a block up to 32 blocks on the box's longest side, more in step with it past that. A computer can read its work, let the vessel go and take hold of it again, and hear when a repair is done.

| Function | Returns |
|---|---|
| `getStatus()` | a table: `formed` (boolean; it stays as it was while part of the frame is not loaded), `status`: `formed`, `open` (a gap in the frame, or no box round the bay), `too_small`, `too_big`, `unloaded` (part of the frame is not loaded: a formed bay keeps holding its vessel and keeps one it let go let go, but does no work until it sees its whole frame again) or `on_ship` (in the plot of a vessel removed, which lingers a while: nothing to form on; a bay built aboard a vessel forms, its box read through the vessel's pose), and once formed `holding` (the one vessel wholly inside the box, held still until its pilot or Helm script thrusts, its repairs are done or somebody presses Let go on its screen; aboard a ship, held to that ship as it flies), `working` (holding it and repairing it), `short` (holding it with work left the bay can't pay for), `crowded` (two or more vessels inside: none is held), `let_go` (the one inside was let go, and is held again only after it leaves the box and comes back) or `done` (the one inside was repaired and let go, the same way); `minSide` and `maxSide` (blocks a side, counting the frame); with a box, `size` (`x`, `y`, `z`) and its corners `min` and `max`; with a gap or a cell not loaded, `at` (`x`, `y`, `z`); holding, `vessel` (its name, `""` for an unnamed one); short, `lack`: what the work wants, `{dust = kind}` (dust in a Dust Tank beside the bay), `{item = id}` (a block in the storage beside it or on its Storage Link Cable) or `{energy = FE}` (the Forge Energy one block costs); holding a vessel the bay keeps a copy of, `copy`: `blocks` (how many it keeps), `savedAt` (the game time it was taken) and `owed` (whether blocks that broke off are still to be marked as ghosts, at the next hold or when this work is done) |
| `getWork()` | a table, always: `fe` (Forge Energy stored), `feMax` (the most it stores), `fePerBlock` (what one block's work costs, for its size) and `blocksPerSecond` (its pace, 8); holding a vessel, `vessel` (its name, `""` for an unnamed one), what is left (its worn blocks looked through at most a second ago), `ghosts` (to put back; not one whose block would land outside the box or in a block of the world there, nor one it can't reach from the hull through ghosts it can put back, which the bay leaves) and `cracks` (worn blocks to mend), what it did since it took hold, `putBack` and `mended` (stages: a failing block is three), and `eta` (the seconds the rest takes at its pace, once paid for); short, `lack` as in `getStatus()` |
| `getNeeds()` | everything the rest of the work on the held vessel wants against what is to hand now, or `nil` when the bay holds none: `vessel` (its name, `""` for an unnamed one); `items` (by item id) and `dust` (by dust kind), each `{need, have, short}`; `energy` `{need, have, short}` in Forge Energy (`need` is `fePerBlock` for every step left; it is fed as the bay works, so a bay short of it still starts); the counts `ghosts` (to put back), `unloaded` (of them, in a place not loaded now: their items are in the bill), `notFromItems` (ghosts Create can't place from items, never put back), `cracks`, `stages` (a failing block is three) and `steps` (ghosts and stages, one block's work each); and `enough` (true when nothing is short). `getStatus()`'s `lack` names only the first thing short; this is the whole bill, as `/void_reclaimer debug bay bill` reads it |
| `start()` | takes hold again of the one vessel wholly inside that was let go (by `stop()`, Let go on its screen, its pilot's thrust or its repairs done) and has not left yet, counting its work afresh; returns the status as `getStatus()` has it, or `pilot_thrusting` while its pilot (or, with nobody seated, a Helm script) thrusts: then it stays let go, for the hold would let it go again at once; or `too_fast` while it moves faster than `repairBay.captureSpeed` (7 blocks a second unless changed), when it stays let go too. Two or more inside, nothing inside, or a bay that is not formed: it does nothing and returns the status |
| `stop()` | lets the held vessel go: it is not held again until it leaves the box and comes back, or `start()`; returns the status |
| `listen()`, `stopListening()` | starts and ends this computer's events from the bay (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_repair_short` | the vessel's name (`""` for an unnamed one) and what the bay lacks, the table `getWork` gives as `lack`: `{dust = kind}`, `{item = id}` or `{energy = FE a block}` | the bay's work on the vessel it holds went short. Told again when what it lacks changes, and for the same want again only once the bay has worked a second without going short: a bay on a trickle of power tells it once, not after every block |
| `vr_repair_done` | the vessel's name (`""` for an unnamed one), the ghosts put back and the stages mended while it was held | the bay has repaired the vessel it held and let it go. A vessel that came in damaged has its copy taken now; if the copy still owed blocks, they are marked as ghosts and put back first, and the event waits for them |

## Uplink Seat (`UplinkSeatPeripheral`)
Read-only: a link needs a player to take it.

| Function | Returns |
|---|---|
| `getSeatId()` | the seat's id, which it keeps for good |
| `getRange()` | how far the seat reaches now, in blocks |
| `isOccupied()` | whether a player is linked from this seat |
| `getOccupant()` | that player's name, or `""` |
| `getFacing()` | the way it faces, as a side's name (`north`, `east`, `south`, `west`); aboard a vessel, in the vessel's own frame |
| `isShielded()` | whether it has an Ion Shield Upgrade |

## Crew Station (`CrewStationPeripheral`)
Type `void_reclaimer:crew_station`. Read-only: a computer gives the controls with the Helm's `giveControls(name)`.

| Function | Returns |
|---|---|
| `getSitter()` | the name of whoever sits here, or nil |
| `isFlying()` | whether they have the vessel's controls |
| `hasHelm()` | whether the station works with a Helm: the nearest of its own vessel. With none it is a seat and nothing more |

## Bunk (`BunkPeripheral`)
Type `void_reclaimer:bunk`, the same of either half of a bed. Read-only: a computer puts nobody to bed and gets nobody up.

| Function | Returns |
|---|---|
| `getOccupant()` | the name of whoever lies in it, or nil |
| `isCharging()` | whether it charged that body at its last look, about a second ago: only aboard a vessel, with power, at the Helm's rate (config `ship.helmCharge`) |

## Table (`TablePeripheral`)
Type `void_reclaimer:table`. Read-only: only a hand lays an item on a table or takes it, so a computer reads what lies there and can't move it (no hopper, funnel or inventory function reaches it either).

| Function | Returns |
|---|---|
| `getItem()` | what lies on this table: `{ name, displayName }`; nil when nothing does, and nil and `"unread"` when the table keeps an item of a mod that is gone. A long table is several blocks, and each has its own item |

## Intake (`IntakePeripheral`)
Type `void_reclaimer:intake`. Read-only: an Intake scoops by being flown mouth first through a dust cloud or a comet's tail, into a tank beside it. It looks once a second, and these say what it saw then.

| Function | Returns |
|---|---|
| `getStatus()` | `"scooping"`, `"still"` (in a cloud, not flying mouth first), `"no_cloud"` (nor a comet's tail), `"no_tank"`, `"full"` (its tank has no room) or `"covered"` (a block is in front of its mouth) |
| `getRate()` | dust a second it puts into its tank |
| `getKind()` | the dust kind it scoops, as an id; nil when it scoops none |
| `hasTank()` | whether a Dust Tank or a fluid tank is beside it |

## Suit Rack (`SuitRackPeripheral`)
Type `void_reclaimer:suit_rack`, on the rack's lower half. Read-only: a hand changes the set, on the body of whoever clicks, or a turtle, for the player who placed it ("The suit API", next).

| Function | Returns |
|---|---|
| `getSet()` | the modules on the rack, a list of `{ name, displayName, socket }`, where `socket` is the part of the body it was worn on; an empty list for none |

### The suit API (turtles only)
Every turtle has a global `suit`; no other computer has it. A turtle beside a Suit Rack changes the set on it for the one worn by the player who placed the turtle, as their own empty hand would. They must be right in front of the rack and still: one who only flies past keeps what they wear. It never changes what anyone else wears. Each takes the turtle's turn and gives `true`, or `false` and why: no Suit Rack there, the player who placed the turtle does not stand before it, nothing to hang up, or nothing on it fits.

| Function | Does |
|---|---|
| `suit.swap()` | on the rack right in front of the turtle, either half |
| `suit.swapUp()` | on the rack above it |
| `suit.swapDown()` | on the rack below it |

## Wall Shelf and Tool Hooks (`ShelfPeripheral`)
Type `void_reclaimer:shelf`. Read-only, as a Table: only a hand puts a stack there or takes it. A shelf has six places and the hooks four, counted from 1 at the top left.

| Function | Returns |
|---|---|
| `getPlaces()` | how many places it has |
| `getItems()` | what is on each place that has something, by its number: `{ name, displayName, count }` |
| `getUnread()` | how many things of a mod that is gone it keeps and can't show |

## Relay (`RelayPeripheral`)
A Relay is a **modem** (since 2026-11-16): `peripheral.getType` answers `modem` first, so `rednet` and every script that looks for a modem work over the relay network, and `peripheral.find("void_reclaimer:relay")` and `peripheral.hasType(name, "void_reclaimer:relay")` still find it as a Relay (its second type). A script that compared `peripheral.getType(name)` to `"void_reclaimer:relay"` has to ask `hasType` instead, and on a wired network a Relay is named `modem_N`, not `void_reclaimer:relay_N`. The rest is read-only, but for `listen()`: a relay does nothing but run, and it runs while it has power.

A message goes from a computer on one Relay to every other computer with that channel open on a relay that has power and that a chain of relays with power reaches from the sender (each hop within a relay's range, which the Dyson Sphere grows). A relay with no power sends and hears nothing. A storm thins a hop near the edge of a relay's range and takes a weak one down; a chain shielded from end to end (an Ion Shield Upgrade on each relay) keeps the storm off. The `modem_message` event is CC's own: `modem_message`, the name the computer knows the relay by, the channel, the reply channel, the message and the distance in blocks between the two relays (0 on the same relay). A computer never hears itself; another on the same relay does. Open channels belong to the computer and are forgotten when it starts again, as on CC's own modem. Not built yet: the link-lost event (it waits for the remote ships of the CC track's item 2), and a computer aboard a remote shell (a parked shell's pack is never ticked).

| Function | Returns |
|---|---|
| `open(channel)`, `close(channel)`, `closeAll()` | opens or closes a channel, 0 to 65535, 128 at a time; `closeAll()` closes this computer's channels on this relay |
| `isOpen(channel)` | whether this computer has the channel open on this relay |
| `transmit(channel, replyChannel, message)` | sends `message` (any value a modem takes) to the computers that hear it, and takes a few FE (config `relayModemMessageFe`, 5; 0 makes it free) from this Relay's buffer, heard or not; a Relay too low to pay and still run its next tick sends nothing; answers nothing |
| `isWireless()` | true: a relay's modem is a radio |
| `getRelayId()` | the relay's id, which it keeps for good |
| `isShielded()` | whether it has an Ion Shield Upgrade |
| `isOnline()` | whether it has power; a dark relay passes nothing on |
| `getRange()` | how far it reaches now, in blocks, while it has power |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getEnergyUse()` | Forge Energy it uses each tick while it runs |
| `getRelayCount()` | how many relays this dimension knows |
| `listen()`, `stopListening()` | starts and ends this computer's events from the relay (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_relay_offline` | why: `unpowered`, the only reason today (a storm thins a link, but darkens no relay) | the relay ran out of Forge Energy and went dark |
| `vr_relay_online` | none | the relay has power again and runs |

```lua
-- Switches a backup generator on (redstone at the back) while the relay is dark.
local relay = peripheral.find("void_reclaimer:relay")
relay.listen()
redstone.setOutput("back", not relay.isOnline())
while true do
  local event = os.pullEvent()
  if event == "vr_relay_offline" then redstone.setOutput("back", true)
  elseif event == "vr_relay_online" then redstone.setOutput("back", false) end
end
```

```lua
-- Two computers, each beside (or on a wired network with) its own Relay, talk by rednet over the relay network.
-- The first computer:
peripheral.find("modem", rednet.open)          -- the Relay is a modem
rednet.broadcast("station: all clear")
-- The other computer, in range of a chain of relays with power from the first:
peripheral.find("modem", rednet.open)
local from, message = rednet.receive(5)        -- from is the first computer's id
print(from, message)
```

## Gravity Generator (`GravityGeneratorPeripheral`)
Its field is on while it is switched on, has power and no redstone signal switches it off. A script sets what a wrench and a sneak-click set, and the strength, which only a script sets, and works its own switch.

| Function | Returns |
|---|---|
| `isOnline()` | whether its field is on |
| `isPowered()` | whether a redstone signal switches it off, which a script can't override |
| `isOn()` | whether its own switch is on; a switched-on generator still needs power and no redstone signal to run |
| `setOn(on)` | switches it on or off (saved; a generator from before the switch is on) and returns the switch's state, as the other setters return what they set. Off goes dark at once, uses no FE (its buffer still fills) and takes its field down; on runs from its next tick with power and no signal. A redstone signal still overrides it |
| `getMode()`, `setMode(mode)` | `"point"` (toward itself) or `"plane"` (onto the face it stands on); an unknown mode is an error |
| `getRadius()`, `setRadius(blocks)` | the field's radius, kept to 1 up to `getMaxRadius()`; the setter returns what it set |
| `getMaxRadius()` | the largest radius this world allows (config `shipBlocks.gravityMaxRadius`) |
| `getShape()`, `setShape(shape)` | `"sphere"` or `"box"`; an unknown shape is an error. A box is a plane field's: in point mode the field is a sphere whatever is set |
| `getBox()`, `setBox(width, height, depth)` | the box's sides in blocks, as a table with `width`, `height` and `depth`: width and depth across the face it stands on and centred on it, height out of that face. Each is kept to 1 up to `getMaxRadius()`; the setter returns what it set. A box costs power by its width times its depth |
| `getStrength()`, `setStrength(share)` | the pull, from -1 to 1 of normal gravity; the setter returns what it set. A negative field pushes: away from the face it stands on in plane mode, so things settle on the far surface, and away from its middle in point mode. A weaker field, either way, uses less power |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getEnergyUse()` | Forge Energy it uses each tick it runs, for its field as set now |

## Artificial Mass (`ArtificialMassPeripheral`)
It has mass while it has power and no redstone signal switches it off: gravity fields then pull on it, and through it on the vessel that carries it (`station/MassPull`).

| Function | Returns |
|---|---|
| `isOnline()` | whether it has mass now |
| `isPowered()` | whether a redstone signal switches it off, which a script can't override |
| `getMass()`, `setMass(share)` | the mass set, kept to 0 up to 1 and to the nearest twentieth (0.333 sets 0.35), as the screen's buttons and the Control Panel's row set it (2026-12-08); the setter returns what it set. Less mass is pulled less and uses less power |
| `getPulledMass()` | the mass fields pull on now: what is set while it runs, 0 while it is dark or switched off |
| `getGravity()` | the gravity where it stands now, whether it runs or not: `x`, `y`, `z` along the world's axes as shares of normal gravity, every field that reaches it added up; all 0 where none does. Its vessel is pushed by this times `getPulledMass()` |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getEnergyUse()` | Forge Energy it uses each tick it runs, for its mass as set now (config `massFeBase` plus the set share of `massFePerMass`) |

## Hull Door, Pressure Door and Hull Hatch (`DoorPeripheral`)
A plain block (a Pressure Door is a Hull Door by another look, and its type is `void_reclaimer:hull_door` too), found through the peripheral capability; a door answers from either half. A script moves it as a hand would, but never against a redstone signal that holds it.

| Function | Returns |
|---|---|
| `isOpen()` | whether it is open |
| `open()`, `close()` | opens or shuts it; false if it was so already or redstone holds it |
| `toggle()` | opens it if shut, shuts it if open; false if redstone holds it |
| `isPowered()` | whether a redstone signal holds it open, which a script can't override |

## Sealed Door (`WreckDoorPeripheral`)
The door of a locked room in a wreck, a plain block found through the peripheral capability (`void_reclaimer:wreck_door`). A script reads it and can't open it: only waking the wreck does, or a hand from inside.

| Function | Returns |
|---|---|
| `isOpen()` | whether it is open; once open it stays open |

## Sliding Hatch, Blast Door and Hangar Door (`SlidingHatchPeripheral`, a `MovingDoorPeripheral`)
A plain block, found through the peripheral capability; a Blast Door joins only Blast Doors and a Hangar Door only its own kind, and the type of all three is `void_reclaimer:sliding_hatch`. A Hangar Door clears its whole opening too, whichever way it folds. Every call moves the whole door the hatch is part of (touching hatches across the same axis that slide the same way, up to 16 x 16). A computer can open it partway and set its speed (the owner's ask of 2026-11-04); a redstone signal at any block of the door holds it fully open, and a script can't move it then.

| Function | Returns |
|---|---|
| `isOpen()` | whether the door is open at all, partway or more |
| `open()`, `close()`, `toggle()` | moves it fully open or shut; false if it was so already or redstone holds it |
| `isPowered()` | whether a redstone signal at any of its blocks holds it open |
| `getOpenness()` | how far open it is going, from 0 shut to 1 open |
| `setOpenness(openness)` | sends it partway; the blocks its panels clear let things through, a whole block at a time from the side away from the wall. False if it is there already or redstone holds it |
| `isMoving()` | whether its panels are still on their way |
| `getSpeed()`, `setSpeed(speed)` | its speed as a share of the usual, from 0.25 to 4, kept with the door; `setSpeed` returns what it was set to |
| `getSize()` | `{blocks, travel}`: how many hatches the door joins, and how many blocks its panels slide to clear it |

## Airlock Panel (`AirlockPanelPeripheral`)
Found on its block entity. It keeps all but one of its room's hull doors shut; a script asks it for a door as a hand on the panel does. A computer that opens a door itself is treated as a hand at that door: the panel shuts both, then opens the one asked for.

| Function | Returns |
|---|---|
| `getDoorCount()` | how many doors its room has, touching doors counted as one; 0 if the room is no airlock |
| `getOpenDoor()` | the door that stands open, counted from 1 (the nearest to the panel), or nil |
| `getState()` | what its lamp shows: `"off"` (no airlock), `"ready"`, `"cycling"` or `"held"` (redstone holds a door open) |
| `cycle()` | shuts the open door and opens the next one; false if it can't: no airlock, on its way already, or redstone holds a door |
| `openDoor(door)` | opens that door once the others are shut; false if it can't, if it is the one open already, or if redstone holds it shut |

## Air Vent (`AirVentPeripheral`)
Found on its block entity. The air is its room's, whichever of the room's vents is asked. CC's own fluid functions (`tanks`, `pushFluid`, `pullFluid`) reach the same air, but only for a computer or modem at the vent's back, where its pipe goes.

| Function | Returns |
|---|---|
| `getAir()` | `{room, size, full, oxygen, carbonDioxide, vents, hole}`. `room` is `"closed"`, `"open"`, `"unloaded"` (part of it isn't loaded) or `"looking"` (just placed or loaded). `size` is in blocks, `full` and the two gases in mB; `size` and `full` are 0 unless it is closed, and then the gases are only what this vent keeps. `vents` is how many share the room. `hole` is `{x, y, z}` in the world, or nil when no one place lets out; a room over 4,096 blocks big is not closed either, and may name a narrow place in it |
| `getMode()` | `"fill"`, `"drain"` (both gases, oxygen first), `"drain_oxygen"` or `"drain_carbon_dioxide"` |
| `setMode(mode)` | sets it, as Create's wrench does; an error for any other name |

## Hull Redstone Link (`HullLinkPeripheral`)
A redstone link on Create's own network: it reaches every link with the same two items in the same order, Create's Redstone Links and Linked Controllers too, so one computer can switch channels and send to any of them.

| Function | Returns |
|---|---|
| `isReceiver()` | whether it receives; else it sends |
| `setReceiver(receiver)` | has it receive, or send; what a script had it send is forgotten when it switches |
| `isOwnVessel()` | whether it talks only to the Hull Redstone Links of its own vessel that are set so too |
| `setOwnVessel(own)` | keeps it to its own vessel, or lets it talk to every link in reach |
| `getSignal()` | the strength it sends or receives now, 0 to 15 |
| `send(strength)` | has it send at least that much, whatever the redstone beside it says; 0 leaves it to the redstone. An error on a receiver |
| `getFrequency()` | the ids of its two items, nil for an empty slot; nil, nil and `"unread"` when one is from a mod that is gone |
| `setFrequency(first, second)` | sets both by id, nil for an empty slot; no item is used |

## Iris Hatch (`IrisHatchPeripheral`)
The same functions as the Sliding Hatch (both extend `MovingDoorPeripheral`), for the whole iris: touching segments across the same axis, 1 x 1 up to 16 x 16. Partway, the segments the round opening covers let things through, from the middle out; fully open, every segment is clear. `getSize()` is `{blocks, width, height}`.

## Alarm Panel (`AlarmPanelPeripheral`)
Sounds the alarm of the vessel it is aboard: every Alarm Light with power goes round, and every Alarm Panel gives a redstone signal, until a hand or a script silences it. Damage to the vessel sounds it too, for `shipBlocks.alarmSeconds`. Off a vessel the panel is only its own redstone signal.

| Function | Returns |
|---|---|
| `isSounding()` | whether the alarm sounds |
| `getReason()` | why: `"called"` (a panel or a script) or `"damage"`; nil while it is quiet |
| `sound()` | sounds the alarm until it is silenced |
| `silence()` | silences it, whatever set it off; the next damage sounds it again |

## Hull Lamp, Light Strip, Nav Light and Alarm Light (`ShipLightPeripheral`)
A ship light shines while it is switched on, has power and has no redstone signal. Touching lights share their power. A dye colours its face (right-click with one); the light it gives is the same.

| Function | Returns |
|---|---|
| `isLit()` | whether it shines now |
| `isOn()` | whether it is switched on; it still needs power and no redstone signal to shine |
| `setOn(on)` | switches it on or off: off goes dark at once, on shines within half a second if it has power |
| `isHeldByRedstone()` | whether a redstone signal holds it off, which a script can't override; false for an Alarm Light, which a signal lights |
| `getColor()` | the dye its face is tinted with, as a name: `white` until it is dyed |
| `setColor(name)` | dyes it, with no dye used up: one of the sixteen dye names (`red`, `light_blue`, ...); any other name is an error that lists them; case and spaces round the name do not matter |
| `isFlashing()` | whether a Nav Light flashes while it shines; false for the others: an Alarm Light goes round whenever it is lit |
| `setFlashing(flashing)` | makes a Nav Light flash or shine steadily, as a wrench does; an error on the others |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getEnergyUse()` | Forge Energy it uses each tick while it shines |

## Hull Camera (`HullCameraPeripheral`)
A small camera on any face of a vessel, station or rock, looking out from the face it sits on. Each has an id, a whole number unique in the world, given when it is placed and kept when its vessel is assembled or set down; a camera broken and placed again is a new one with a new id. A computer turns it up to 60 degrees each way from the way it faces and zooms it 1x to 4x; the camera keeps what it was set to, and each player's picture turns there at 30 degrees a second.

| Function | Returns |
|---|---|
| `getId()` | its id, the number a Video Screen or Feed Card will name it by, and a program's `feed` on the `display` API ("The `display` API": `{ kind = "feed", camera = id }` on the `"world"` or `"hud"` display) |
| `getLabel()` | its name, or nil when it has none |
| `setLabel(name)` | names it (an empty name clears it), as any rename of a block does; over 32 characters is an error; false when a datapack or addon refused it |
| `getFacing()` | the way it looks, as a side's name (`up`, `north`, ...); aboard a vessel, in the vessel's own frame |
| `getRange()` | how far it sees, in blocks: its own range, or the config's `hullCamera.cameraDefaultRange` (64) until one is set |
| `setRange(blocks)` | sets how far it sees, kept between 1 and the config's `hullCamera.cameraRangeLimit` (96); returns the range it took |
| `turn(yaw, pitch)` | turns it `yaw` degrees right of the way it faces (left below 0) and `pitch` up (down below 0), each kept between -60 and 60, as its picture sees right and up (aboard a vessel, with the vessel); returns the yaw and pitch it took |
| `getTurn()` | the yaw and pitch it was last turned to (0, 0 until turned): what it was set to, which a picture may still be turning toward |
| `setZoom(zoom)` | sets its zoom, kept between 1 (its whole view) and 4 (a quarter of it across); returns the zoom it took |
| `getZoom()` | its zoom, 1 until set |

## Video Screen (`VideoScreenPeripheral`)
A plain screen that shows a Hull Camera's picture. Screens placed side by side in one plane, facing the same way, join into one screen up to 8 wide by 6 high, as CC monitors do, and the joined screen shows one camera, its feed; any screen of it answers for all of it. A linked Feed Card used on it sets the feed too. It shows the camera's live picture, its SENSOR picture, or the camera's number or NO FEED when it has neither. A program draws text, boxes, lines and gauges over the picture through the `display` API: "A Video Screen as a display".

| Function | Returns |
|---|---|
| `getFeed()` | the id of the camera the joined screen shows, or nil when it shows none |
| `setFeed(id)` | sets the camera the joined screen shows, by its id; nil, 0 or below clears it. The camera need not be loaded |
| `getCameras()` | the Hull Cameras loaded now in the screen's dimension, by id: a list of tables `{id=, label=, x=, y=, z=}`, `label` nil when it has none and `x`, `y`, `z` the block the camera is in in the world (aboard a vessel, where the vessel holds it now). A camera with no id yet (set by a command) is left out |

## Wall Screen (`WallScreenPeripheral`)
Type `void_reclaimer:wall_screen`. A Video Screen as a thin panel: it has `getFeed`, `setFeed` and `getCameras` as above and is a display in the same way (its `getType()` there is `"void_reclaimer:video_screen"`), and it joins other Wall Screens, not Video Screens. With no camera on, it shows one of a few built-in pictures, the same across the joined screen; what a program draws lies over it. For a dark ground to draw on, `setPicture("off")`.

| Function | Returns |
|---|---|
| `getPicture()` | the name of the picture the joined screen shows while no camera is on: `"orbits"`, `"waves"`, `"stars"`, `"dawn"`, `"chart"` or `"off"` |
| `setPicture(name)` | shows that picture on the joined screen; an unknown name is an error |
| `getPictures()` | every name `setPicture` takes, as a list |

## Registry Plate (`RegistryPlatePeripheral`)
A plate on a hull's side with its vessel's name and number in lit letters; plates side by side share one name, and any of them answers for its vessel. Its functions are the Helm's of the same names, so a vessel with no Helm has them too.

| Function | Returns |
|---|---|
| `getRegistryNumber()` | the vessel's registry number, such as `"VR-0412"`, or nil on a station and on no vessel |
| `getVesselName()` | the name the plate shows, or nil: its vessel's, docked too; on a station, the station's; off both, the last one it had |
| `setVesselName(name)` | names the vessel, docked or not; `""` takes its name away. An error on no vessel, or for a name longer than a block's may be |
| `getLogbook()` | the vessel's log, or nil: `{ distance, jumps, crashes, builtDay }`, as the Helm's |
| `isTransponderOn()`, `setTransponder(on)` | whether the vessel's name shows in others' contacts (nil on no vessel), and turning that on or off (an error on no vessel) |

## Wired Hull Plate and Wired Conduit (`WiredPlatePeripheral`)
A hull plate with a wire in it, and the thin conduit that is the same wire in a pipe (it is the same block entity, so one set of functions reads both): Forge Energy put into one runs on through the wired blocks it touches and into any lamp, Relay or battery that touches them. It carries power and never drains a machine.

| Function | Returns |
|---|---|
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getEnergyPerStep()` | the most it hands on to each touching block in one step (4 ticks) |

## Carved Block (`CarvedBlockPeripheral`)
A block cut into 128 flat pieces with the Plate Carver, each of any block.

| Function | Returns |
|---|---|
| `getPieces()` | table by block id of how many pieces it has of each (`{["void_reclaimer:hull_plating"] = 64}`); 128 make a whole block. A block of a mod that is gone is there by its old id |

## Cover Frame (`CoverFramePeripheral`)
A frame of a hull plate's weight and strength that wears the look of one full block a player puts in it, whole or in any of the plates' shapes.

| Function | Returns |
|---|---|
| `getCover()` | the id of the block it looks like (`"minecraft:stone"`), or nil while it is bare or its cover's mod is gone |

## Marking (`MarkingPeripheral`)
A thin sheet of paint on a flat side of a block: a line, an arrow, a number, a letter, a warning sign or a part of a landing circle. A computer can read one; only a turtle can put one on or change one, and it pays for it ("The marking API", next).

| Function | Returns |
|---|---|
| `getMarking()` | the name of what it shows: `"line"`, `"arrow"`, `"7"`, `"a"`, `"caution"`, `"landing_circle"` |
| `getMarkings()` | list of every name there is, which `marking.place` takes |
| `getColor()` | its dye, by name (a warning sign stays yellow and black whatever this says) |

### The marking API (turtles only)
Every turtle has a global `marking`; no other computer has it. The program names the marking and its colour, and each one put on or changed takes one Marking from any of the turtle's slots. Each `place` and `stencil` takes the turtle's turn and gives `true`, or `false` and why: no Marking to use, no room, no flat side to paint, a sign that takes no color, or it shows that already. A refusal takes nothing. A name or colour there is none of is an error.

| Function | Does |
|---|---|
| `marking.place(name [, color])` | paints the block behind the empty space in front, or paints over the marking there; `color` is one of the sixteen dye names, and without it a new one is white (hazard stripes yellow) and an old one keeps its own |
| `marking.placeUp(name [, color])` | the same above the turtle |
| `marking.placeDown(name [, color])` | the same below it |
| `marking.stencil(name [, color])` | paints over what the Stencil painted into the side of the hull plate right in front; a bare side is refused |
| `marking.stencilUp(name [, color])` | the same for the plate above the turtle |
| `marking.stencilDown(name [, color])` | the same for the plate below it |
| `marking.list()` | every name the others take |

## Stenciled plate (`StenciledPlatePeripheral`)
A whole hull plate with markings painted into its sides by the Stencil. `side` is the way the side faces: `"up"`, `"down"`, `"north"`, `"south"`, `"east"` or `"west"`; on a ship, the ship's own ways, which stay as they were when it was assembled however it turns. A computer can read them; only a turtle can change one, and it pays for it (`marking.stencil`, "The marking API"). Painting a bare side and wiping one are done by hand.

| Function | Returns |
|---|---|
| `getSides()` | list of the painted sides |
| `getMarking(side)` | the name of what that side shows, as the Marking's, or nil for a bare one |
| `getMarkings()` | list of every name there is, which `marking.stencil` takes |
| `getColor(side)` | its dye, by name (a warning sign stays yellow and black whatever this says), or nil for a bare side |

## Hull Battery (`HullBatteryPeripheral`)
A vessel's store of Forge Energy: charged from any side, it feeds everything it touches. With wired plates and other batteries it evens out by how full each is.

| Function | Returns |
|---|---|
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy stored, and the most it stores |
| `getTransferRate()` | the most it takes in from one source, or hands to each touching block, in a tick |

## Jump Drive (`JumpDrivePeripheral`)
A ship block that charges with Forge Energy for a jump (jump drive PR 3), and starts its vessel's jump (PR 4b). It takes power from any side and gives none back. The drives aboard one vessel pool their charge; a drive on no vessel is a pool of one. A computer jumps to the places the drive's **owner** knows (the player who placed it, while they are online: their marks, which are their waypoints, then the places they have been near): a drive placed by a machine, or one whose owner is away, knows none.

| Function | Returns |
|---|---|
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy this drive holds, and the most it holds |
| `getChargeRate()` | the most it takes in a tick |
| `getVesselEnergy()`, `getVesselCapacity()` | what the drives aboard its vessel hold together, and the most they hold |
| `getDrives()` | how many drives are aboard its vessel, this one included |
| `getPlaces()` | the owner's places, marks first: a list of tables with `name`, `kind` (`"mark"`, or a known place's kind such as `"void_reclaimer:relay"` or `"void_reclaimer:station"`), `dimension`, `x`, `y`, `z`, and aboard a vessel `distance`, `cost` (FE, for the mass of the vessel and every hull joined to it) and `reason`, missing when a jump there could start now |
| `canJump(name [, options])` | `true`, or `false` and why a jump to the owner's place `name` (a mark first, then a known place, ignoring case) could not start now: `not_deep_space`, `no_vessel`, `unknown_place`, `no_drive`, `spooling` (so is a hull joined to it), `resting` (its last spool was cancelled less than a spool's length ago), `catching_up` (the vessel woke behind and its orbit catch-up has not moved it yet: a few seconds at most), `other_dimension`, `too_far` (past the range at the Dyson tier reached), `holding` (a Mag Clamp locked, a tug holding or a Docking Clamp keeping a rock aboard, or a clamp or tug of another vessel holding this one; the same of any hull joined to it), `tied` (a swivel bearing, rope, spring or docking connector aboard, or aboard a hull joined to it, ends on a block of the world or on a hull not loaded, and `options.force` is not true), `too_long` (the vessel, with what is joined to it, reaches past about 104 blocks from its middle), `in_pull`, `target_in_pull` (a black hole's pull), `not_charged`, `station` (a station would go along, or is the vessel itself, and `options.station` is not true). `options` as `jump` reads them |
| `jump(name [, options])` | starts the vessel spooling for a jump there: `true`, or `false` and why, as `canJump` says, or `cancelled` when an addon refused it. The jump comes once the spool is done (config `jump.spoolTicks`, 10 s) and the far end shows a clear spot. `options` is a table: `station = true` lets it take a station along, `force = true` lets it break the joints that tie the vessel to blocks of the world, as it jumps (their items drop; one tied to a hull not loaded is refused still). Without them such a jump is refused, `station` or `tied`: a computer never moves a station or breaks a joint unasked |
| `cancel()` | stops the vessel's spool; nothing was paid. Whether it had one |
| `getSpool()` | the vessel's spool, `place` and `ticksLeft` (0 once it waits only for the far end), or nothing |
| `listen()`, `stopListening()` | starts and ends this computer's events from the drive (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_jump_spooling` | the place's name, the seconds to the jump, its cost in FE | the vessel started spooling, by a computer or a pilot |
| `vr_jump_stopped` | the place's name, why: `cancelled`, `no_vessel`, `not_charged` (the charge drained), `in_pull`, `holding`, `no_clear_spot`, `far_end_not_loaded` or another reason of `canJump` | the spool ended with no jump; nothing was paid |
| `vr_jumped` | the place's name, the blocks it went, the FE it paid | the vessel jumped |

```lua
-- Jumps to a mark once the drives hold enough, then says how it went.
local drive = peripheral.find("void_reclaimer:jump_drive")
drive.listen()
while true do
  local ok, why = drive.canJump("Home")
  if ok then break end
  print("Waiting: " .. why)
  sleep(5)
end
drive.jump("Home")
local event, _, place, a, b = os.pullEvent()
while event ~= "vr_jumped" and event ~= "vr_jump_stopped" do
  event, _, place, a, b = os.pullEvent()
end
print(event == "vr_jumped" and ("Jumped " .. math.floor(a) .. " blocks to " .. place) or ("Stopped: " .. a))
```

## Cargo Railgun and Railgun Catcher (`RailgunPeripheral`)
| Function | Returns |
|---|---|
| `getLoad()` | how many of its 27 slots hold something |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getRange()` | a railgun only: how far it reaches now, in blocks |
| `getTarget()` | a railgun only: where its Catcher is, as `x`, `y` and `z`, or nothing |
| `getReachable()` | a railgun only: the Catchers it can fire to, a list of tables: its own Catcher when it is in this world and in reach, then the Catcher of each live Cargo Relay launched for this railgun. Each has `dimension`, `x`, `y`, `z` (the Catcher's block, in a ship's own blocks aboard one), `linked` (`true` for the Catcher it is linked to now) and, through a relay, `relay`, the relay's id. A Sensor Card still makes the link: a script reads which Catcher in which world a gun serves |
| `canFire()` | a railgun only: `true`, or `false` and why not: `empty`, `no_target`, `out_of_range`, `no_energy` or `reloading` |
| `fire()` | a railgun only: fires all it holds: `true`, or `false` and why not, which can also be `refused` |
| `listen()`, `stopListening()` | starts and ends this computer's events from it (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_railgun_fired` | its Catcher's `x`, `y` and `z`; how many stacks went | a railgun fires. A shot that was stopped or `refused` sends nothing |
| `vr_railgun_arrived` | `true` if the Catcher caught the crate, `false` if it came down beside it or was knocked off course on the way; then the id of the Cargo Relay it came down through from the other world, or `nil` for a crate fired in this world | a Catcher only: a crate sent to it ends its flight |
| `vr_relay_failing` | the Cargo Relay's id (a string), then the game ticks it has left | a Cargo Relay linking this railgun to its Catcher will fail soon: told at both ends, each in its own world, once, as its life falls to `railgun.relayWarnTicks` (72,000, an hour) |

A dispatcher that fires again only when the last crate is in:

```lua
local gun, catcher = peripheral.wrap("left"), peripheral.wrap("void_reclaimer:railgun_0")
catcher.listen()
while true do
  if gun.fire() then
    local event, name, caught = os.pullEvent("vr_railgun_arrived")
    if not caught then print("a crate was lost") end
  else
    sleep(5)
  end
end
```

## Probe Launcher (`ProbeLauncherPeripheral`)
| Function | Returns |
|---|---|
| `getRange()` | how far it fires now, in blocks |
| `getCoils()` | how many coils are fitted |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getTarget()` | where it is aimed, as `x`, `y` and `z`, or nothing |
| `setTarget(x, y, z)` | aims it |
| `isBlind()`, `setBlind(on)` | whether it ignores its target and fires as far as it can the way it faces |
| `getHeading()` | which way it faces: `compass` from 0 for north clockwise, and `elevation`, in degrees |
| `canFire()` | `true`, or `false` and why not: `no_payload`, `no_casing`, `no_target`, `out_of_range`, `no_rotation`, `no_energy` or `no_owner` (a shell, and nobody has placed or opened the launcher) |
| `fire()` | fires: `true`, or `false` and why not, which can also be `refused` |
| `listen()`, `stopListening()` | starts and ends this computer's events from it (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_probe_fired` | the target's `x`, `y` and `z`; the payload as `{name, count}` | it fires. A shot that was stopped or `refused` sends nothing |

## Charging Pad (`ChargingPadPeripheral`)
A pad does nothing but run, and it pays only for the drones it charges and the bodies standing on it. A computer next to it also lists the helper drones in its reach and gives them jobs, as a player does with sneak-use on the drone's item (CC track, item 8). A drone in reach is any drone within `getRange()` blocks of the pad, charged or not; a job's links follow the same rules a player's do: a ferry's source and destination must be blocks with an item inventory, a miner's mine point must be asteroid rock, and a link in a chunk that is not loaded is refused as nothing there (a drone never loads a chunk). A pad gives jobs only to the drones of the player who placed it, and to drones with no owner (the owner's answer of 2026-11-14, "a per-owner rule"); a pad placed by a machine (a deployer), or before pads had owners, has none and directs only drones with none: break it and place it again.

| Function | Returns |
|---|---|
| `getDronesCharging()` | how many drones it charged at its last look, about a second ago |
| `getBodiesCharging()` | how many bodies standing on it it charged at its last look, about a second ago: players' and parked ones |
| `getRange()` | how far it reaches for drones, in blocks |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getEnergyUse()` | Forge Energy it uses each tick for each drone it charges; a body costs by the energy it takes (config `helper.padBodyFePerEnergy`, 10) |
| `getWatchSignal()` | the redstone strength the pad gives now, on every side, 0 to 15: what a watch drone at it sees (the watch drone, PR 3, 2026-11-19): 5 while weather forms, 10 under its warning, 15 while it is here or rocks are on course (and for 10 s after the last); 0 when all is calm or no drone watches from it. It falls within 2 s of the drone stopping |
| `getDrones()` | the drones in reach, the nearest first, each a table: `id` (a text to pass to the functions below), `x`, `y`, `z`, `battery` (0 to 1), `status` (`idle`, `working`, `waiting`, `blocked`, `going_home`, `charging`, `working_low`, `ship_gone`, `ship_fast`, `links_away`), `job` (`ferry`, `mine`, `collect`, `repair`, `watch` or `none`), `complete` (it has what it needs to work), `carrying`, `fluid` (the id of the fluid aboard a ferry, as saved, so one from a missing mod still names itself; nil when it carries none) and `fluidAmount` (its mB, 0 for none), `yours` (this pad may give it a job), and the links it has as `source`, `destination`, `mine`, `collect`, `repair` (its pad) and `watch` (its pad), each a table of `x`, `y`, `z`. A repair drone with no work its pad's storage can pay for also has `wants`, what the nearest work lacks: `{item = "void_reclaimer:hull_plating"}` or `{dust = "void_reclaimer:metallic"}` (the first kind short, by id) |
| `setFerry(id, sx, sy, sz, dx, dy, dz)` | sets the drone to take from the inventory at the first position to the one at the second, or fluid from one tank to another (a Dust Tank's dust is one); it errors with the reason when it cannot |
| `setMine(id, mx, my, mz, dx, dy, dz)` | sets the drone to dig the asteroid rock at the first position and bring it to the inventory at the second |
| `setCollect(id, x, y, z[, tankX, tankY, tankZ])` | sets the drone to gather cloud dust at the position and bring it to its owner, or, given a second position, to the Dust Tank there (any block that holds dust as a Dust Tank does; `getDrones` gives it as `destination`). A second position with no Dust Tank, or in a chunk that is not loaded, is refused, and so is one missing a number |
| `setRepair(id)` | sets the drone to repair round this pad (block wear PR 7): it mends and refills the vessels within `helper.homeRange` (128) of the pad, paid from the pad's storage as it works (its Dust Tanks and containers, as a Fabricator reads its storage), and waits at the pad when there is nothing to do; `getDrones` gives the pad as `repair` |
| `setWatch(id)` | sets the drone to watch from this pad (the watch drone, 2026-11-19): it flies to the pad and holds there, and with the pad broken it holds still; `getDrones` gives the pad as `watch`. At the pad it warns of the weather and of rocks on course, debris and drifting (`vr_watch` below) |
| `clearJob(id)` | takes the drone's job away: it stays where it is, with what it carries |
| `listen()`, `stopListening()` | asks for this pad's events on the calling computer, and ends that; each answers false when there was nothing to do. Not kept over a restart |

A drone that carries something (or holds dust) refuses a new job, `setFerry`, `setMine`, `setCollect`, `setRepair` and `setWatch` alike, until it has delivered or its job is cleared: a new job would strand the load. An id that is no drone, a drone out of reach, or one this pad may not direct (`yours` is false), errors too, `clearJob` included.

| Event | Values after the block's name | When |
|---|---|---|
| `vr_watch` | what a watch drone at this pad saw: `forming` (weather due within the Storm Scanner's 300 s, none picked yet), `warning`, `active`, `over` (a warned or active storm has ended) or `rocks`; the weather's id, or nil for `forming` and `rocks`; the seconds that go with it (until it comes, or until it ends; 0 for `over` and `rocks`); how many rocks are on course for the pad, debris and drifting rocks coming nearer within the Storm Scanner's 300 s (0 but for `rocks`) | once per change, never every second: the weather's stage changed, or rocks came on course within `helper.watchRange` (64) of the pad after 10 s with none. Not told for a warning an addon cancelled (`WatchDroneWarningEvent`) |

## Data Monolith (`MonolithPeripheral`)
Read-only. Its tributes come out through any inventory peripheral.

| Function | Returns |
|---|---|
| `isOnline()` | whether it has power |
| `isRaised()` | whether its whole shape has been filled |
| `getTrust()` | how far the villagers here trust you, from 0 to 100 |
| `getSector()` | the sector it calls villagers to, numbered from 0 |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getLogsDecoded()` | how many relic logs have been decoded, for the whole world |
| `isDecoding()` | whether it is decoding a log now |
| `getEnergyUse()` | Forge Energy it uses each tick while it runs |
| `listen()`, `stopListening()` | starts and ends this computer's events from it (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_monolith_raised` | none | the last block of its shape goes in and it starts to call villagers |
| `vr_house_built` | the house's corner `x`, `y` and `z`; its design's id | villagers finish a house, a repair included |
| `vr_villager_arrived` | none | a survivor comes to the village |
| `vr_tribute` | the trust the tribute was sized by; the items as a list of `{name, count}` | the village gives its tribute. What the Monolith has no room for stays in the village, so empty it first |

```lua
-- Empties the Monolith into a chest each time the village gives.
local monolith = peripheral.wrap("top")
monolith.listen()
while true do
  os.pullEvent("vr_tribute")
  for slot in pairs(monolith.list()) do
    monolith.pushItems("bottom", slot)
  end
end
```

## Data cores and log shards as disks (`ArchiveMedia`)
A data core or a log shard goes in a CC disk drive like any disk, with CC's `disk` peripheral: `disk.hasData`, `disk.getMountPath`, `disk.getLabel` (the item's name). The disk is read-only text, flat, one `README.txt` and one `log-NN.txt` for every log of the carrier's kind that the world's archive has decoded, in story order (`log-01.txt` first), each file the log's title, a blank line and its text. A log shows once a Monolith has decoded it, so the disk never says more than the Codex's Journal does. The README names the carrier and how many of its kind's logs are decoded (`Logs decoded: 2 of 5.`); a core with no kind says it carries no logs. The files are as the archive stood when the disk went into the drive: take it out and put it back to read a log decoded since.

**Old programs (item 11).** After the logs come the Lua programs the earlier AIs left, each saved with one of the kind's logs and shown once that log is decoded, as `<name>.lua`; the README counts them (`Programs saved: 1 of 1.`) and says so only for a kind that has some. A program is plain Lua with its author's comments: read it, copy it to a computer (`copy <path>/shelter.lua shelter`) and run it. Programs found so far (what each takes and does; the index of them all, by kind and log, broken on purpose or not and with what bug, is built from the scripts in `docs/found-scripts.md`, and `python3 tools/found_scripts.py --check` holds this table to it):

| Kind and log | Program | What it does |
|---|---|---|
| ship, 1 "The Count" | `the-count [seconds]` | For a turtle with an empty bag, facing a Cloud Siphon, with a chest (or any inventory) under it: every 60 seconds or the number of seconds given it takes everything the siphon has made (`turtle.suck`, through the siphon's item capability), puts it in the chest (`turtle.dropDown`), and says and writes on `/count.log` (a line a count, with the day) how many came in and of what, with the siphon's density and shaft speed (`Count 3: 14 in 60 s (metallic_grains 14). Density 0.62, shaft 64 rpm.`). A count is short when it is under three fifths of what the good counts averaged, or empty, and the line says why from the siphon's readings: the shaft is still (its speed is 0), the siphon is outside a cloud (density 0), the cloud is thinner or the shaft slower than on the good counts, or the cloud is too thin to make anything. It stops, saying so, when the siphon holds items the turtle cannot take (face the siphon) or the bag is full (no chest under it). A turn takes the turtle a second or so of game time: every call that reads the world waits a tick, so only slots with something in them are asked what they hold |
| ship, 2 "The Furnaces" | `furnaces [seconds]` | Writes a board of the machines on the computer's wired network on a Holo Projector beside it or on the network (`setLines`), every 5 seconds or the number of seconds given, and writes again only when the board has changed: `THE FURNACES`, `3 of 4 turning`, then a line for each Cloud Siphon (`Siphon 1  64 rpm, density 0.62, 14 waiting`), Electrolyzer and Spinner (`Spinner 1  17%, 64 rpm`, the progress to the next batch), or `<name> N  still` when its shaft does not turn (a shaft turning the other way is turning). It says on the computer, once, when a machine `has stopped`, `is turning again`, `is on the network, turning` (or `still`) or `is gone`; a machine keeps its number and a new one takes the next. It stops, saying so, with no projector or with none of the three machines on the network |
| ship, 3 "The Forest Trade" | `ledger [seconds]` | Keeps a book of what the chests and other inventories on the computer's network hold together (every `peripheral.find("inventory")`, through the generic `list()`; a store that does not answer is left out of that look). Says `The Ledger: 2 stores, 74 items of 2 kinds.` once, then looks every 10 seconds or the number of seconds given (whole, at least 1), and when the totals change says `Traded. Out: emerald 64. In: oak_log 12.` (or only `Out: ...` or `In: ...`), the ids without their mod, sorted. The same line, with `Day N.` in front, is appended to `/ledger.log`. Stock moved from one store to another changes nothing and makes no line. When the set of stores changes (one joins, leaves or goes dark) it says `The stores changed: now N stores.` (or `The stores are gone.`) and counts again from there, so a store that went dark is not a sale. A machine's output slots are stores too, so what a machine makes shows as an In; a stack moving between two stores while one look is reading them may be counted twice or missed, and the next look puts it right. With no inventory on the network it says so (`ledger: no chest or other inventory on this network`) and stops |
| ship, 4 "The Rain" | `shelter [weather ...]` | Shuts every Hull Door, Hull Hatch, Sliding Hatch and Iris Hatch on the computer's wired network when a Sky Sensor reports weather on its way (any, or only the weather named, such as `ion_storm`), and opens again only the doors it shut when the weather ends. It reads the weather already on when it starts, and leaves a door that redstone holds. It needs a wired modem on the computer, the sensor and each door |
| ship, 4 "The Rain" | `weather-note` | **Broken on purpose, to be mended by the player.** For a computer beside a Sky Sensor: says the weather in a line ("Calm: nothing in the sky.", "Warning: ion storm in 45 seconds, strength 60%.", "Toxic air is here for 5 minutes more, strength 25%."). The file as found does not crash: it says "no Sky Sensor found" with one in reach, because it asks for `void_reclaimer:sky-sensor` where the type is `void_reclaimer:sky_sensor` (the comment tells a player to read the name letter by letter); mended, it runs. `LuaProgramsTest` runs the unfixed and the mended file side by side on CC's VM and pins that the mend is one character; a real-computer GameTest runs the file as found and mended, each beside a real Sky Sensor under a calm sky: the one says no Sky Sensor is found, the other finds the real sensor by its type and says the sky is calm |
| ship, 5 "The Lots" | `square [seconds]` | Writes a status board on a Holo Projector beside the computer or on its wired network (`setLines`), every 5 seconds or the number of seconds given, and writes again only when a line has changed: the energy every store on the network holds (`Power  N of M FE`, through CC's `energy_storage`), the helper drones in reach of the Charging Pads on it (`Drones N in reach, M working`, each counted once) and the Sky Sensor's weather (`Sky    calm`, or the weather, its state and the time left). What it does not find is left off the board, and with none of them the board says `Nothing here to count.` A real-computer GameTest runs it beside a real Hull Battery, a real Charging Pad with a real drone, a real Sky Sensor and a real Holo Projector: the first board, then the board written again for the battery's charge, for a drone at work and for a storm, one change at a time. |
| ship, 5 "The Lots" | `bridge [seconds]` | Writes a board of the vessel on a Holo Projector beside the computer or on its wired network (`setLines`), read from the Helm the computer is beside or joined to (a Helm built into a ship), every 2 seconds or the number of seconds given (at least 1), and writes again only when a line has changed. The lines, in order: `THE BRIDGE: <vessel>`; who has the Helm (`Docked to Haven`, `Flown by <pilot>`, `Flown by a computer`, `Holding still: its computer was lost`, `Parked, nobody at the Helm`, `Nobody at the Helm`); `Speed 12.3 blocks/s, heading 270 (west)`; the thrusters (`4 thrusters: fuel 60%, energy 75%`, or `No thrusters`); then each of these only when it has something to say: `G 2.3, load 1.2 of 10` (from `getG()`: the pull this tick, the load that wears the blocks and the load they hold; `, ease off` once the load is four fifths of the limit; no `of` when G-force wear is off; left off while both are under a twentieth of a g), `Autopilot: hold position at 1,200, 64, -30`, `Black hole: small, 540 blocks off, reach 900`, `Orbit: lap 4 minutes, closest 30, edge 12` (`falling in` or `leaving` when it is not bound, `INSIDE edge` when the closest pass is inside the edge) and `Dock: Haven, 40 blocks out, ready` (or `no signal`, `face blocked`, `not lined up`). Lines are cut to the projector's `getSize()`. It only reads (it calls only `get...` and `is...` on the Helm), so a pilot, an autopilot or another program keeps the ship. With no Helm, a Helm that is not on a ship or no projector it says so and ends; if the Helm goes away it writes `The Helm is gone.` on the board and ends. It is the one found script that calls the `vr` library (`require "vr"`) |
| ship, 6 "Last Burn" | `last-burn [blocks]` | For a turtle that carries a Mechanical Drill (a Drilling Turtle): digs a straight tunnel into the rock it faces, up to 16 blocks or the number given, and always keeps the fuel for the way out (a step in is taken only when the fuel after it would still cover the steps back; what the drill burns for a block is learnt from the first one it digs, and kept back too). It turns round early when its last slot is taken (the bag is full), or when it meets a block it cannot break, then backs out to where it started and says how far it went, why it turned round and how much fuel is left. A turtle with fuel switched off says nothing of fuel in its last line. A real-turtle GameTest runs it on a real Drilling Turtle in a tunnel of real asteroid rock: fuel that runs short (20 fuel: six blocks in, home with 2), a number of blocks asked (home with the fuel it counted), bedrock the drill may not break, and a bag whose last slot the first block fills, each to the unit of the turtle's fuel and the block it stopped at. |
| ship, 6 "Last Burn" | `formation [seconds]` | For a computer beside a Helm (or on its wired network) on a ship with no pilot in the chair: keeps the vessel at the nearest other vessel's speed with the Helm's `matchVelocity()`, looking again every 2 seconds (or the seconds given, at least 1). It says once when it keeps pace with a vessel (by name, or "a vessel with no name"), once when it loses it (out of range or gone) and goes on looking for another, and waits, saying so once, while a pilot sits at the Helm or a clamp holds the ship. A match that stands is not asked for again. It does not hold a place beside the lead, only its speed, so the gap it started with stays. Ctrl+T lets go of the Helm (`clearAutopilot()`, `clearInput()`). Unit-tested on CC's Lua VM with a stand-in Helm, and run by a real computer beside a real Helm in `CCRealComputerGameTests` |
| ship, 6 "Last Burn" | `fuel-gauge` | **Broken on purpose, to be mended by the player.** For a computer beside a Helm: says "Fuel: 62 of 100 (62%)" and the same for energy ("none aboard" for a ship with no store), and adds "Under a quarter: keep one correction back." under 25%. The file as found stops with an error before it prints anything, because its one broken line reads `helm.getSupplies` where it should call `helm.getSupplies()` (the comment points a player at "the line that asks the Helm for its supplies"); mended, it runs. `LuaProgramsTest` runs the unfixed and the mended file side by side on CC's VM and pins that the mend is exactly the two brackets; a real-computer GameTest runs the file as found and mended, each beside the same real Helm aboard a real vessel: the one stops with the error, the other calls the Helm and reads its four keys |
| ship, 6 "Last Burn" | `braking` | **Broken on purpose, to be mended by the player.** For a computer beside a Helm built into a ship: says the ship's speed, the most the thrusters can push (`getAcceleration()`) and how many seconds and how many blocks the ship needs to stop (speed over push, and speed squared over twice the push, the distance rounded up), and "At rest: nothing to stop." under a twentieth of a block per second. The file as found does not stop or complain: it prints numbers twenty times too big, because its one broken line divides the push by 20 (`helm.getAcceleration() / 20`) as if the push were per tick when it is already in blocks per second, each second, like the speed (the comment tells a player to check the units and "read what is done to it before it is used"); mended, it is exact. After the numbers it also says when the burn would pull the blocks harder than the load they hold: `Warning: that burn pulls 5.0 g at the most, over the 4 g the blocks hold. Ease off.` (the push in g, one g being 32 blocks per second each second, against `getG().limit`; nothing when the limit is 0, G-force wear off), worked out from the same `push`, so the file as found keeps quiet where the mended one warns, and mending the one slip mends this too (the owner's answer of 2026-11-19, `t1119a-bridge-shows-g`). `LuaProgramsTest` runs the unfixed and the mended file side by side on CC's VM and pins that the mend deletes exactly " / 20". A real computer runs it too (`CCRealComputerGameTests`, `docs/progress/braking-gt.md`) beside the Helm of a held vessel: at rest it says "At rest: nothing to stop."; sent at two blocks a second it prints the Helm's own speed and push and the twenty-fold times and distances. The Helm it reads is idle (nobody flies it), and an idle Helm reads its vessel's real velocity (`docs/progress/idle-helm-velocity.md`), so it tells a drifting ship on its own (`docs/progress/braking-idle-gt.md`; before that fix the test had the computer take the Helm first, `docs/progress/braking-gt.md`) |
| mind, 1 "Advisory" | `advisory [seconds]` | Adds up every energy store on the computer's wired network (any block of ours that holds Forge Energy, through CC's own `energy_storage` peripheral) and says, every 10 seconds or the number of seconds given, how much is stored, whether it is rising, steady or falling, and when it will be empty at the rate it saw last |
| mind, 2 "Handover" | `roll-call` | Calls the roll of every Relay on the computer's network (a wired modem on it and on each Relay, or beside it): each one's name, the start of its id, whether it is lit, how far it reaches, whether it is `shielded` or `unshielded` (a dark Relay has no reach to say) and its energy, then `N of M answer.`; then every Uplink Seat on the network (2026-11-15): `name (id): free` or `linked to NAME`, how far it reaches and whether it is shielded; it then listens (`listen()`) and says each time a Relay goes dark (with the reason) or answers again, and how many are left, and after each such change reads the seats again (a seat sends no events) and says the ones that changed. Ctrl+T stops it and the Relays' events with it. A second thread of the program only listens and writes down the events, so two Relays that go dark or answer in one tick are both said (the seat calls after the first wait for the next tick, and an event that comes meanwhile is lost to the thread that waits); a real computer beside two Relays charged in one tick and a seat runs it in a GameTest (`docs/progress/roll-call-events.md`) |
| mind, 3 "Watch" | `orbit-keeper [burn] [seconds]` | Watches the orbit of the vessel the Helm is built into (a computer beside the Helm or on its wired network; the Helm's `getOrbit()`), every 5 seconds or the number of seconds given, and says it when it changes: the closest pass against the black hole's edge, and for a bound orbit the farthest pass and the lap; an orbit that is not bound is told as falling past or leaving. It warns once when the closest pass comes within 0.3 edge radii of the black hole's inner band, where a passing hull's blocks break (it reads the band from `getOrbit()`), dips into the band or lies inside the edge, and says when it is clear again, says once when nothing pulls the vessel, and says once when the Helm's parking hold is on (the hold stops an orbit). With `burn` it also lifts the closest pass: it takes the Helm (first to count its thrusters, which a Helm nobody flies does not, and it lets go again when the vessel cannot burn), turns the nose along the velocity and pushes forward only on the far side of the lap until the closest pass stands 0.6 edge radii outside the inner band, then lets go of the Helm (on Ctrl+T too). It gives up after 90 seconds of burning, refuses with a pilot at the Helm, no thruster pushing forward or no fuel or power, and does not try again until the closest pass has been clear of the edge. Ctrl+T stops it |
| ship, 7 "Manifest" | `manifest [seconds]` | Lists the helper drones in reach of every Charging Pad on the computer's network (a wired modem on it and on each pad, or beside it), each once: the start of its id, its battery, its status and its job, `carrying` if it holds something; then, every 10 seconds or the number of seconds given, says when a drone comes into reach, goes out of reach (with how many are left, down from the most it has seen), changes its status or job, or drops below a quarter of its battery. It gives no orders: the pad's `setFerry`, `setMine` and `setCollect` do A real-computer GameTest runs it beside a real Charging Pad and a real drone: the count, the drone's row, and the change of its job to a ferry once the test gives it one |
| ship, 7 "Manifest" | `rota [file] [seconds]` | The orders half of the helper-drone scheduler, beside `manifest`: for a computer beside a Charging Pad, or joined to one by a wired modem, reads a plan file (`rota.txt` or the one named) with one job to a line (`ferry x y z to x y z`, `mine x y z to x y z`, `collect x y z`, whole numbers, `#` begins a note) and, every 10 seconds or the number of seconds given, gives each job no drone holds to the nearest idle drone of the pad's owner (no job, nothing carried, half charged or more) through the pad's `setFerry`, `setMine` and `setCollect`, and says so. A job is held when a drone's own links already name its kind and every place of it, so the script keeps no state: a lost drone's job goes to the next idle drone, and the same line twice wants two drones. It reads the file again at every look, tells a bad line or a pad's refusal once, says how many jobs wait for a drone when the count changes, and never clears a job (a line taken out is not recalled; `clearJob` would strand what a drone carries) |
| ship, 7 "Manifest" | `dispatch [seconds]` | Fires the Cargo Railguns on the computer's network (a wired modem on it and on each gun and Catcher, or beside it) at their Catchers, one crate at a time, each gun in turn: a gun fires when `canFire` says it can, and the next shot waits until a Catcher says the crate is in (`vr_railgun_arrived`) or a minute has gone. It says whether each crate was caught, came down beside the Catcher or was not heard of, and counts what was sent and caught. A gun that cannot fire says why once (`empty`, `no_target`, `out_of_range`, `no_energy`, `reloading`) and is asked again every 5 seconds or the number of seconds given. Hold Ctrl+T to stop; it says what it sent and what was caught. A real-computer GameTest runs it beside a real Cargo Railgun and a real Railgun Catcher: a gun with no energy is said so once however often it is asked, then the shot, the catch counted and the empty hold, in the program's own words; and a crate knocked off course on the way is told as having come down beside the Catcher, none caught. That test found two faults in the script: a real computer lists a gun and a Catcher by their block entity types (`void_reclaimer:cargo_railgun`, `void_reclaimer:railgun_catcher`, found with `peripheral.hasType`), not by the id of the generic methods, and CC drops an event that arrives while a call to a block waits for its tick, so the gun's target is asked before the shot and nothing is called between the shot and the wait (`docs/progress/dispatch-gt.md`) |
| ship, 7 "Manifest" | `stowage` | **Broken on purpose, to be mended by the player.** For a computer beside a chest, a barrel or any other inventory, or joined to one by a wired modem (CC's own generic `inventory` peripheral, so no block of ours is needed): says for each store in the order of their names how many slots are in use of how many it has and how many things in all, and under it how many of each kind, the most first and equal counts by name; with more than one store it adds the total. The file as found does not complain: its loop counts the slots from the first to the one before the last (`for slot = 1, size - 1 do`), so a stack in a store's last slot is never on the list and the count is one stack short (the comment tells a player to look at "where each count starts and where it ends"); mended, it counts them all. `LuaProgramsTest` runs the unfixed and the mended file side by side on CC's VM and pins that the mend deletes exactly " - 1"; a real-computer GameTest runs the file as found and mended, each beside a real chest holding a stack in its last slot, and reads what CC's own `inventory` peripheral gave them |
| ship, 2 "The Furnaces" | `stoke` | **Broken on purpose, to be mended by the player.** For a computer with a redstone signal that comes and goes at one of its sides (a lever, a button, a pressure plate): counts the strokes, a stroke being a side that was off and is on, and says each one, `Stroke 7, from the left.`, with the side it came from; a side already on when it starts is not a stroke; `stoke 40` counts forty and ends with `Done: 40 strokes.`, and a bad number (`0`, `-3`, `1.5`, `many`) gets `Use: stoke [strokes]`. The file as found never waits: its loop looks at the six sides over and over (`redstone.getInput`) and never yields, so CC stops it after a few seconds with "Too long without yielding", every time (the comment tells a player to "look at how this one waits" and that the machine will tell a program when a signal has changed, if it asks); mended, it waits for the `redstone` event at the top of the loop (`os.pullEvent("redstone")`), one line added. `LuaProgramsTest` runs the unfixed and the mended file side by side on CC's VM with stand-ins that raise CC's own error after too many looks without a wait, and pins that the mend adds exactly that one line; a real-computer GameTest runs the file as found and mended, each beside a real redstone signal, and reads CC's own error and the strokes it printed |
| ship, 7 "Manifest" | `desk` | **Broken on purpose, to be mended by the player.** For a computer with a disk drive beside it, or on its wired network (CC's own `disk` API, so no block of ours is needed): says when a disk is put into a drive and what it is, `Disk in the left drive: "Genesis", 3 files and 1 folder.` (the drive's side, or its network name such as `drive_0` with no "the"; the disk's label or `no label`; the files and folders at the top of it; `nothing to read on it` for a music disk), and says when it is taken out, `Disk out of the left drive.`; a disk already in a drive when it starts is not said. The file as found does not complain: it waits for an event called `disk_insert`, which CC never sends (CC sends `disk` when a disk goes in and `disk_eject` when it comes out), so it says when a disk comes out and not a word when one goes in (the comment tells a player the fault is one word and a name, and gives the line that prints what the machine tells a program, `while true do print(os.pullEvent()) end`); mended, the one name is `disk`, seven characters for four. `LuaProgramsTest` runs the unfixed and the mended file side by side on CC's VM with stand-ins for the disk and file calls and the events, and pins that the mend changes that one name and nothing else; a real-computer GameTest runs the file as found and mended, each beside a real disk drive with a real Data Core put in it and taken out, and reads what each said |
| ship, 3 "The Forest Trade" | `worth` | **Broken on purpose, to be mended by the player.** For a computer beside a chest, a barrel or any other inventory, or joined to one by a wired modem (CC's own generic `inventory` peripheral, so no block of ours is needed): adds up every kind over every store and says what the stock is worth in emeralds at the price list at the top of the file (an oak log 1, an iron ingot 2, a gold ingot 5, a diamond 12, an emerald 1), a line a kind, `  64 minecraft:oak_log at 1 each: 64 emeralds`, the line worth the most first and equal lines by name; what is not on the list follows, `  8 minecraft:wheat_seeds: not on the list`, and is left out of the sum; the last line is `Worth: 100 emeralds.`. The file as found prints every line of the list and then stops with CC's own error, `attempt to call global 'pluarl' (a nil value)`, because its last line calls a name nobody defined (`pluarl(total, "emerald")` where the file has `plural`); the comment tells a player to read the line it stops at "for a name that nothing in the program ever made"; mended, the two letters go the other way round and the length is the same. `LuaProgramsTest` runs the unfixed and the mended file side by side on CC's VM and pins the error and that the mend changes nothing else; a real-computer GameTest runs the file as found and mended, each beside a real chest of oak logs, diamonds and seeds, and reads the error CC printed and the sum |
| ship, 1 "The Count" | `short` | **Broken on purpose, to be mended by the player.** For a computer beside a chest, a barrel or any other inventory, or joined to one by a wired modem (CC's own generic `inventory` peripheral, so no block of ours is needed): adds up every kind over every slot of every store and says which kinds there are fewer than 64 of, or fewer than a number given (`short 200`), the fewest first and equal counts by name, `  12 minecraft:iron_ingot, 52 short`, and then `3 kinds short of 64.`, or `Nothing is short of 64.` when none is; an argument that is not a whole number is refused with `Use: short [number]`. The file as found works with no number and, given one, prints `Short of 50:` and then stops with CC's own error, `attempt to compare number with string`, because the number was kept as the text that was typed (`limit = (...)` where the mend is `limit = tonumber((...))`, ten characters more); the comment tells a player to read the line it stops at, where "two things are being put side by side that are not the same kind of thing". `LuaProgramsTest` runs the file as found and mended side by side on CC's VM and pins the error, that nothing is listed before it and that the mend changes nothing else; a real-computer GameTest runs the file as found and mended, each beside a real chest of oak logs, iron ingots, diamonds and seeds, told `short 50`, and reads the error CC printed and the list |
| ship, 5 "The Lots" | `share <ways>` | **Broken on purpose, to be mended by the player.** For a computer beside a chest, a barrel or any other inventory, or joined to one by a wired modem (CC's own generic `inventory` peripheral, so no block of ours is needed): adds up every kind over every slot of every store, and for each kind, by name, says how many each share gets when it is split that many ways (a whole number, 1 or more) and how many are over, then how many are over in all ("Nothing left over." when none are, "The stores are empty." when there is nothing). As found, the line that adds to that total says `local` again inside the loop, so the total the last line reads is never added to and it always says "Nothing left over."; the mend is taking that one word out (`local over = over + left` to `over = over + left`). The file's last comment says one word makes a second total with the same name. |
| mind, 2 "Handover" | `stock [part of a name]` | **Broken on purpose, to be mended by the player.** For a computer beside a chest, a barrel or any other inventory, or joined to one by a wired modem (CC's own generic `inventory` peripheral, so no block of ours is needed): adds up every kind over every slot of every store and says, kind by kind by name, how many there are and in how many stacks, `  12 minecraft:iron_ingot in 1 stack`, then `In all: 87 items in 4 stacks.`; its first line says how many stores and how many of their slots are full, `1 store, 4 of 27 slots full.`. Given a part of a name (`stock iron`, any case, plain text) it lists only the kinds with it, or says `Nothing with "iron" in its name.`; an empty store says `The stores are empty.`. As found, the line that walks a store's slots says `ipairs`, which stops at the first empty slot (CC's `list()` leaves a hole for every empty one), so nothing after a store's first gap is counted and the stores look emptier than they are; the mend is one letter fewer (`ipairs(store.list())` to `pairs(store.list())`). The file's last comment says that line has one letter too many. |

A datapack adds one with a file at `data/<namespace>/found_scripts/<kind namespace>/<kind path>/<log order>/<name>.lua` (`extension-points.md`).

```lua
local path = disk.getMountPath("right")
for _, name in ipairs(fs.list(path)) do print(name) end
print(fs.open(path .. "/log-01.txt", "r").readAll())
```

## Heater (`HeaterPeripheral`)
Read-only: fuel goes in through funnels and hoppers, power through Forge Energy cables.

| Function | Returns |
|---|---|
| `getHeat()` | `"cold"`, `"heated"` or `"superheated"`: what a Basin above it gets |
| `getFuel()`, `getBurnTicks()` | pieces of fuel waiting, and ticks left on the piece burning now |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |

## Solar Tracker (`SolarTrackerPeripheral`)
Both tiers, the Solar Tracker and the Solar Tracker Mk II. Read-only: sunlight sets what it gives.

| Function | Returns |
|---|---|
| `getSpeed()` | the speed it turns the network at (RPM), 0 in the dark |
| `getStressCapacity()` | the stress capacity it adds, in SU |
| `getSunlight()` | the effective sky light it turns by, 0 to 15; deep space's sun is 10, full output |
| `getOutputShare()` | the share of its full output the light gives, 0 to 1 |

## Solar Panel (`SolarPanelPeripheral`)
Read-only: sunlight sets what it makes.

| Function | Returns |
|---|---|
| `getGeneration()` | Forge Energy it makes each tick in the light it has now |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getSunlight()` | the effective sky light it makes energy by, 0 to 15; deep space's sun is 10, full output |
| `getFacing()` | how much its top faces the sky, 0 to 1: 1 off a ship, less as its ship turns away |
| `getOutputShare()` | the share of its full output the light gives, 0 to 1 |

## Folded Solar Wing (`SolarWingPeripheral`)
Every Solar Panel function reads it too, for all its sheets together: `getGeneration()` is 0 until it is all the way out.

| Function | Returns |
|---|---|
| `isOpen()` | whether it is out, or on its way out |
| `getOpenness()` | how far out it is now, 0 folded to 1 all the way |
| `setOpen(open)` | unfolds (`true`) or folds (`false`) it and the wings beside it that open the same way; an error naming what is in its own way when it has no room |
| `hasRoom()` | whether it has the room to unfold; `true` when it is out |
| `getWings()` | how many wings move as one with it, itself among them |

## Swarm Dish (`SwarmDishPeripheral`)
The swarm and the sky set what it takes; the mapping split is set at any dish, one for the whole swarm.

| Function | Returns |
|---|---|
| `getGeneration()` | Forge Energy it took in its last tick: its share of the swarm's power while it sees the sun |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `seesSun()` | whether it sees the sun, as it last looked (once a second) |
| `getDishesSharing()` | how many loaded dishes that see the sun share the swarm's power now |
| `getSwarmPower()` | the swarm's whole power now, in Forge Energy a tick, before it is shared |
| `getMappingShare()` | the share of the live satellites that map signals instead of beaming light, 0 to 1 |
| `setMappingShare(share)` | sets that share for the whole swarm, 0 to 1 (anything else is an error); returns the share set |
| `getSatellites()` | `{ light = n, mapping = n }`: the live satellites that beam light and those that map |

## Greenhouse (`GreenhousePeripheral`)
Read-only: the sun and its water set what it makes (oxygen, PR 2, 2026-11-19). Once a second it turns water into oxygen for the Spires: config `greenhouse.greenhouseOxygen` (25) mB in full sun, using as much water, less of both in dimmer light, by its vessel's turn, and on Ruined Earth by the sky era (a quarter while ruined, half while healing, all of it restored).

| Function | Returns |
|---|---|
| `getOxygenMade()` | millibuckets of oxygen it made in its last second: 0 in the dark, short of water, or with its oxygen tank full |
| `getRate()` | millibuckets of oxygen it makes each second in full sun |
| `getSunShare()` | the share of its full output the sun gives it, 0 to 1 |
| `getMirroredLight()` | how many times as fast it works in the Dyson swarm's mirrored light, water and oxygen both: 1 with no light satellites, rising evenly to 1.5 at 500 (config `dyson.earthLightBonus`); 1 off Ruined Earth |
| `getWater()`, `getOxygen()` | millibuckets in its water tank and its oxygen tank |
| `getCapacity()` | the size of each tank, in millibuckets |

## Powered Press (`PoweredPressPeripheral`)
Its items are read and moved by CC's own inventory methods: slots 1 to 4 are its pads, 5 to 12 what it made (powered-press, 2026-12-25).

| Function | Returns |
|---|---|
| `getStatus()` | `"pressing"`, `"empty"` (nothing on its pads that it can press), or why it waits: `"full"`, `"no_power"`, `"no_dust"`, `"redstone"`, `"switched_off"` (by `setEnabled`), `"disabled"` (in the settings) |
| `getProgress()` | how far through its stroke it is, 0 to 1 |
| `getEnergy()`, `getEnergyCapacity()` | the Forge Energy it holds and the most it can |
| `getDust()`, `getDustCapacity()` | the dust in its own tank, `{ [kind] = amount }`, and the most it holds; it draws more from a Dust Tank touching it as it runs short |
| `isEnabled()`, `setEnabled(on)` | whether it may work, and a switch for it: off, a stroke waits where it is; saved with the block |

## Recycler (`RecyclerPeripheral`)
Its one slot is read and moved by CC's own inventory methods: anything goes in, and only what it refuses comes out. CC's own `pushFluid(tank)` sends its dust to another tank, one kind a call (recycler-block, 2026-12-26).

| Function | Returns |
|---|---|
| `getStatus()` | `"recycling"`, `"taking_issued"` (an issued part, for no dust) or `"empty"`; why it waits: `"full"` (no room for all of the item's dust), `"no_power"`, `"redstone"`, `"switched_off"` (by `setEnabled`), `"disabled"` (in the settings); why it leaves the item: `"holds_something"`, `"no_worth"`, `"kept_out"` (by a datapack's tag), `"refused"` (by an addon), `"too_much"` (more dust than its tank holds) |
| `getProgress()` | how far it is with the item it works on, 0 to 1 |
| `getEnergy()`, `getEnergyCapacity()` | the Forge Energy it holds and the most it can |
| `getDust()`, `getDustCapacity()` | the dust in its tank, `{ [kind] = amount }`, and the most it holds of each kind |
| `isEnabled()`, `setEnabled(on)` | whether it may work, and a switch for it: off, the item it works on waits; saved with the block |

## Steam Turbine (`SteamTurbinePeripheral`)
Read-only: ice and fuel go in through funnels and hoppers.

| Function | Returns |
|---|---|
| `isRunning()` | whether it is boiling, and so turning, now |
| `getSpeed()`, `getStressCapacity()` | the speed it turns the network at (RPM) and the stress it adds (SU), 0 while it stands still |
| `getWater()`, `getWaterCapacity()` | water in its tank and the tank's size, in mB |
| `getIce()`, `getFuel()` | ice items waiting to melt, and pieces of fuel waiting |
| `getBurnTicks()` | ticks left on the piece of fuel burning now |

## Fabricator (`FabricatorPeripheral`)
A computer reads the queue and the output, can cancel a job, and queues one itself, paid from the containers touching the Fabricator (its storage links: a chest, a barrel, a Create vault, another Fabricator's output). It has no body, so a job it queues costs no body energy; it costs Forge Energy instead (the owner's answer of 2026-11-14), `fabricator.fePerEnergy` (100) for each unit of energy the recipe would cost a body (a plain crafting recipe is one unit, the Fabricator's own recipes say), taken when the job is queued from the Fabricator's buffer and, for what it lacks, from the batteries touching it (`low_power` when they hold too little), and Forge Energy still makes a job faster, as for any job; a recipe that needs a milestone is refused. A recipe that takes dust is paid from the dust sources touching the Fabricator, or aboard its ship (a Dust Tank), and after them from the reserve of the player who placed it, while they stand within `fabricator.bodyDustRange` blocks (8; the owner's answers of 2026-11-14, "If I am near it, it can pull from a body or shell", and of 2026-11-15, "Only the player who placed the Fabricator": no one else pays however near, and a Fabricator nobody placed, or placed before it remembered, takes no player's dust; the reserve belongs to the mind, so it is the same in a body or a shell): `missing_dust` when they hold too little, and a cancel gives the placer back what their reserve paid, and puts what a tank paid back into a tank with room for all of it (a cancel is refused when none has, and a tank's dust never goes into a player's reserve). A world that limits crafting to known recipes (`doLimitedCrafting`) leaves a computer the crafting recipes that the player who placed the Fabricator has learned (the owner's answer of 2026-11-14: "Use the recipes the Fabricator's owner has learned"), and locks it out of the others (`locked`). One of the Fabricator's own recipes behind a milestone is `locked` for a computer too, unless the player who placed the Fabricator has reached that milestone (the owner's answer of 2026-11-15: "Milestone recipes too, once the owner has reached the milestone"; no one else's milestone counts); a Fabricator nobody placed (a fake player, a deployer's say, is nobody), or placed before it remembered, or whose placer is not in the game, leaves it none. Addons are asked about a computer's job as about a player's (`FabricatorJobQueuedEvent`, with NeoForge's fake player), and a job it queues has no owner. What a job makes leaves through pipes and funnels. Standing orders (`setStock`) make the Fabricator queue such jobs itself, to keep a stock in the storage: its auto-crafting.

A recipe is named by its id: `minecraft:stick`, or just `stick` for a vanilla one; our own are `void_reclaimer:...`. A reason is one of `not_a_recipe`, `locked`, `queue_full`, `missing_dust`, `missing_items` or `refused` (an addon stopped it).

Standing orders have two limits to know. Two orders for recipes that undo each other (an ingot into a block and back) can keep each other busy for ever, each making what the other spends: keep one of them to a recipe that has no way back. And an order that is short of items looks again every second, copying the storage each time (up to `fabricator.storageSlots` slots): with a big storage and many orders waiting on items, give them fewer slots or clear them.

| Function | Returns |
|---|---|
| `getJobs()` | the queue, the job being worked first: one `{recipe, name, count, progress}` each, `progress` from 0 to 1 |
| `getQueueLimit()` | how many jobs its queue holds at most |
| `getPayMode()`, `setPayMode(mode)` | where a job's items are paid from: `both` (the storage first, then a body: the default), `storage` or `body`. A computer's own jobs are paid from the storage alone, so `body` leaves it nothing to pay from |
| `getOutputMode()`, `setOutputMode(mode)` | where what a job makes goes: `slots` (its nine output slots: the default) or `storage` (every few ticks the slots are emptied into the storage touching it, or aboard its ship; they fill only when that has no place for it: no room, or none its labels allow) |
| `getOutput()` | its nine output slots: slot number to `{name, count}`, empty slots left out |
| `cancel(index)` | cancels job `index` (from 1, as `getJobs` lists them): what the storage paid goes back into the storage touching the Fabricator or aboard its ship, as far as it has room, and the rest (a body's items, and what the storage has no room for) into the output, as a computer has no body to give it back to; `false`, with nothing changed, unless the output could hold all of what the job took, or when the job took dust from a body (only its owner cancels that one); a job paid from dust sources has its dust put back into the first with room for all of it, and is refused when none has. An index with no job raises an error |
| `isWaitingForRoom()` | whether the job in front is done and waits for room in the output. While its output goes into the storage and something waits there that the storage did not take, also why and the item's id: `no_storage` (none is linked), `no_place` (no container is for it: no label for it, none holds it, no empty one without a label) or `full` (the containers for it have no room) |
| `craft(recipe, count)` | queues `count` jobs (1 when left out, at least 1) of the recipe, paying from the storage touching it, and the Forge Energy each costs. Returns how many it queued, and, when that is fewer than asked, why it stopped (a reason above, or `low_power`). Nothing is paid for a job it did not queue |
| `canCraft(recipe)` | `true` when `craft` would queue it now, else `false` and the reason; nothing is paid and addons are not asked |
| `getMissing(recipe)` | what the storage is short of for the recipe: one `{name, count}` each, `count` being how many are missing, and `accepts` (up to 16 item ids) when the ingredient takes more than one item, such as any planks, where `name` is one of them. Empty when it has everything, or the id is no recipe it runs. Dust is not counted |
| `getStorage()` | what the storage touching it holds and a job could use: one `{name, count}` for each item, as its screen counts it |
| `setStock(recipe, keep)` | gives it a standing order: keep `keep` (1 or more) of what the recipe makes in the storage touching it. Every second (`fabricator.stockTicks`) it queues one job, as `craft` does, for each order that is short, never more than two jobs of one order waiting at once, and into any place of the queue, the last included (the owner's answer of 2026-11-14: orders fill the queue, and a player or a computer finds a place when a job finishes or is cancelled); what its output and its queue hold counts as held, and so does what the storage holds in every slot of it, however many. A recipe whose result carries data (a named item) counts only items with that same data. An order for the same recipe is replaced. Returns `true`, or `false` with `disabled` (the config switches auto-crafting off: `fabricator.stockOrders` is 0) or `too_many` (it holds as many orders as that allows, orders it can't read included). A recipe it doesn't run, or an amount out of range, raises an error |
| `clearStock(recipe)` | takes away that recipe's order: `true`, or `false` when it had none |
| `getStock()` | two values: its orders, in the order given, and how many saved orders it can't read (kept as saved, as a pack may bring their recipe back, and counted against the most). Each order is `{recipe, name, keep, held, status}`, `name` being what the recipe makes. `status` is `stocked` (`held` is enough), `making` (short, but its jobs already in the queue are all it may have there), `ready` (short, and the next check queues a job) or why it can't, as `canCraft` says: `missing_items`, `queue_full`, `not_a_recipe` (a recipe that is gone stays in the list), ... |
| `clearUnreadStock()` | lets go of the orders it can't read, for good, and says how many it was |
| `savePattern(recipe)` | saves a pattern for that recipe: one a whole tree of crafts may be planned from (auto-crafting on request, a later step); it makes nothing by itself. Saving one it holds already is `true` and changes nothing. Returns `true`, or `false` with `disabled` (the config switches patterns off: `fabricator.patterns` is 0) or `too_many` (it holds as many as that allows, patterns it can't read included). A recipe it doesn't run raises an error. A computer has no body, so no milestone or learned recipe is asked for (a player's screen asks for them) |
| `forgetPattern(recipe)` | forgets that recipe's saved pattern: `true`, or `false` when it had none |
| `getSavedPatterns()` | two values: its saved patterns, in the order saved, and how many saved patterns it can't read (kept as saved, as a pack may bring their recipe back, and counted against the most). Each is `{recipe, name}`, `name` being what the recipe makes, or `minecraft:air` for a recipe that is gone (its pattern stays in the list). Not `getPattern`, the Grid's cells |
| `clearUnreadSavedPatterns()` | lets go of the saved patterns it can't read, for good, and says how many it was |
| `planTree(item, [count])` | what a tree of `count` (one when left out) of `item` (an item id) would take and make, planned from the saved patterns a computer may use (a recipe behind a milestone only once the player who placed the Fabricator has reached it; in a world that limits crafting to known recipes, only the crafting recipes the player who placed the Fabricator has learned) over what the storage touching the Fabricator holds: `true` and a table, or `false`, why and a detail. The table has `runs` (all the patterns' runs), `ticks` (the whole job), `dust`, `steps` (each `{recipe, name, made, runs}`: the pattern's recipe, what it makes, how many a run makes, how many runs), `takes` and `makes` (each `{name, count}`; `makes` is the item asked for with the surplus and what the recipes give back), and the Forge Energy the job would cost: `fe`, against `feAvailable` (what the buffer and the batteries touching the Fabricator hold now) and `feBuffer` (the most the buffer holds: a job dearer than that can only be paid with a battery's help). Why: `no_pattern` (no saved pattern makes `name`, and `missing` of it are short), `cycle` (patterns that loop; `name`), `too_big` (more than `limit` runs), `no_room` (it makes more than the output holds), `missing_items`, `bad_request`. Nothing is paid; the queue and the dust are asked by `queueTree` |
| `queueTree(item, [count])` | queues that tree as ONE job (the same job a player's tree is), paid from the storage touching the Fabricator alone, its dust from the dust sources touching it or aboard its ship, and Forge Energy (from the buffer and the batteries touching it) in place of body energy; the job has no owner, and a `cancel` puts what the storage paid back into it. `true` and how many runs, or `false`, why and a detail as `planTree` says, or `queue_full`, `low_power`, `missing_dust` or `refused` (an addon stopped it). Nothing is taken unless the whole tree is queued. A count below 1 raises an error |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in its buffer, and its size |
| `isPowered()` | whether its last tick of work ran on Forge Energy, and so faster |
| `listen()`, `stopListening()` | starts and ends this computer's events from it (see "Events" at the top) |
| `getPattern()` | the pattern laid out in its Grid: cell number (1 to 9, row by row) to `{name, count}`, empty cells left out |
| `getPatternRecipe()` | the crafting recipe that pattern lays out, as an id, or nil |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_fabricator_done` | the recipe's id; what went into the output, a list of `{name, count}` | a job finishes and its items are in the output |

## Dust Tank (`DustTankPeripheral`)
Read-only: dust goes in and out by hand, or to a Fabricator.

| Function | Returns |
|---|---|
| `getDust()` | what it holds: dust kind id to amount (`void_reclaimer:metallic = 12.5`), kinds it holds none of left out |
| `getTotal()` | all it holds, every kind together |
| `getCapacity()` | the most it holds of each kind (`dust.tankCapacity`) |

## Strapped Fuel Tank (`StrappedTankPeripheral`)
Read-only. Pieces in a row are one tank, and any of them answers for all of it. CC's own fluid functions (`tanks`, `pushFluid`, `pullFluid`) work on it too.

| Function | Returns |
|---|---|
| `getTank()` | `{ name, amount, capacity }` in millibuckets; an empty tank's name is `minecraft:empty` |
| `getFilled()` | how full it is, 0 to 1 |
| `getPieces()` | how many blocks the tank is made of |

## Storage Link Cable (`StorageLinkCablePeripheral`)
A block with no power and no setup, with no block entity, so CC finds it through the block capability, as with the Sky Sensor. It is the cable that carries a Fabricator's (or a Blueprint Printer's) storage link along: a container touching any cable of a run that touches the Fabricator counts as touching it, as far as the config `fabricator.cableBlocks` (64) cables. Read-only: the peripheral says what the run it is in reaches. Every place is an offset from this cable, not a position, as a block on a vessel has coordinates millions of blocks off the world's.

| Function | Returns |
|---|---|
| `getNetwork()` | `{ cables, limit, truncated, linking, storage, readers }`: `cables` is how many cables the run has (at most `limit`), `truncated` is true when it goes on past the limit and the far cables are left out, `linking` is false while the config `fabricator.storageLinks` is off (then no Fabricator counts any of this); `storage` lists each container touching the run as `{ block, dx, dy, dz, slots }` (a double chest is two entries, though a Fabricator counts it once), and `readers` each Fabricator or Blueprint Printer touching the run as `{ block, dx, dy, dz }`, both nearest cable first |

```lua
local cable = peripheral.wrap("top")
local net = cable.getNetwork()
print(net.cables .. " cables, " .. #net.storage .. " containers, " .. #net.readers .. " Fabricators")
for _, box in ipairs(net.storage) do
  print(box.block, box.dx, box.dy, box.dz, box.slots .. " slots")
end
```

## Storage Label (`StorageLabelPeripheral`)
A plate on a container with a filter slot, plain or marked as an overflow. A computer reads any label. It sets and clears plain items only: a Create filter in the slot (a List, Attribute or Package Filter) is a real item, which a hand puts in and takes out. What it shows counts at once: a Fabricator whose storage the container is in puts what matches there first, and what matches an overflow only when no label and no container holding it already takes it. A blank label does nothing. An overflow with nothing in the slot takes everything that is left.

| Function | Returns |
|---|---|
| `getFilter()` | `nil` for a blank label, `nil` and `"unread"` for one whose filter can't be read (its mod is gone; such a label takes nothing until a filter is set), or `{ name, displayName, filterItem }`: the item's id, its name as shown, and whether it is a real Create filter |
| `setFilter(item)` | shows the plain item with this id, such as `"minecraft:iron_ingot"`; true when it is set, false (nothing changes) while the slot holds a real filter. An error for an unknown item and for a filter item |
| `clearFilter()` | blanks the label; false (nothing changes) while the slot holds a real filter, or the label keeps one that can't be read |
| `isOverflow()` | whether the label is marked as an overflow |
| `setOverflow(overflow)` | marks it (true) or takes the mark off (false), as a wrench does; the filter stays |

```lua
local label = peripheral.wrap("top")
if not label.setFilter("minecraft:iron_ingot") then
  print("A real filter is in the way: " .. label.getFilter().displayName)
end
```

## Blueprint Printer (`BlueprintPrinterPeripheral`)
It prints the deployed schematic it holds, one block every `printerTicks`, from the storage beside it (see "Blueprints" in `docs/design/ships-and-stations.md`). A computer reads what it is doing and pauses it; the schematic goes in and out by hand.

| Function | Returns |
|---|---|
| `getStatus()` | what it is doing: `empty`, `unreadable`, `not_deployed`, `no_file`, `on_a_vessel`, `paused`, `no_power`, `missing`, `blocked`, `far`, `printing` or `done` |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy in the buffer, and its size |
| `getEnergyUse()` | Forge Energy each block costs |
| `getRange()` | how far from it a cell may be, in blocks |
| `getMissing()` | the id of the first item its last pass could not find beside it, or nil |
| `getLeft()` | cells left to fill, in reach or not, as of its last pass; a cell in a chunk that is not loaded counts as left |
| `getPrinted()` | blocks it has printed |
| `isPaused()`, `setPaused(paused)` | whether a computer has paused it, and a pause or a go-on (a redstone signal pauses it as well) |

## Shield Pylon (`PylonPeripheral`)
Read-only.

| Function | Returns |
|---|---|
| `isRaised()` | whether its whole shape has been filled |
| `getCells()`, `getCellsNeeded()` | Shield Cells it has taken, and how many it needs |
| `getSlurry()` | millibuckets of Bio-Nutrient Slurry it holds |
| `getCharge()` | how far its charge has come, from 0 to 1 |
| `getSector()` | the corner sector it stands in, numbered from 0 |
| `isReceiverDriven()` | whether a Quantum Receiver turns it; another generator turns it but charges nothing |
| `getSwarmShare()` | the share of its stress the Dyson swarm carries now, from 0 to the config's `earth.pylonSwarmShare` (a quarter), by the Forge Energy fed into it (swarm-shield-power) |
| `getSwarmEnergy()` | Forge Energy it took a tick over the last second, on average |
| `listen()`, `stopListening()` | starts and ends this computer's events from it (see "Events" at the top) |

Events, after `listen()`:

| Event | Values after the block's name | When |
|---|---|---|
| `vr_pylon_charged` | none | its charge is full, once |

## Holo Projector (`HoloPeripheral`)
Lines count from 1. Writing text switches the projector to text and `setSource` to a readout: the last writer wins.

| Function | Returns |
|---|---|
| `getLines()` | every line, as a list of strings |
| `getLine(n)` | line `n`, or `""` past the last one |
| `setLine(n, text[, color])` | writes one line (cut at 48 characters); `true`, or `false, "no_such_line"` |
| `setLines({ ... })` | replaces all the text; long entries wrap on to the next lines |
| `clear()` | removes all the text |
| `setColor(color)` | colour of lines that have none of their own: `0xRRGGBB`, `"#RRGGBB"` or a dye name such as `"cyan"` |
| `getScale()` / `setScale(x)` | size of the picture, 0.25 to 4 (held to that range) |
| `getHeight()` / `setHeight(x)` | blocks above the projector, 0 to 4 (held to that range) |
| `setBillboard(on)` | whether the picture turns to face the viewer |
| `setModel(id)` | shows a GeckoLib model, turning slowly: `"entity/mining_probe"` means `geo/entity/mining_probe.geo.json` (a bare id means ours); `false` for a malformed id. A client without that model shows "NO MODEL" |
| `setBody()` | shows each viewer their own body |
| `getModel()` | the model shown, or nil |
| `setGlobe(name)` | shows `"dyson"` or `"earth"` with its live progress; `true`, or `false, "unknown_globe"` |
| `setShip()` | shows a miniature of the ship the projector stands on, or else the nearest within 64 blocks |
| `setMap()` | shows a top-down map of the blocks around the projector, with dust, bodies and ships |
| `setNetworkMap()` | shows a map of this dimension's relays and what the lit ones reach, zoomed out to show them all |
| `setContactMap()` | shows a map of what a Vessel Sensor sees: its reach and the vessels in it, those holding others at their Docking Clamps in green. It reads the sensor `pin` points at, or else the nearest, and each picture takes one scan's energy from it; unpowered, the reach goes dark and no vessel is drawn. It needs no computer to keep going |
| `getMode()` | `"text"`, `"readout"`, `"model"`, `"body"`, `"globe"`, `"ship"` or `"map"`, or an addon's mode by its whole id (`"addon:radar"`) |
| `getModes()` | every mode the projector can show, by the names `getMode()` gives, sorted |
| `setMode(mode[, subject])` | shows a registered mode from now on (a bare id means ours), an addon's too: `setMode("addon:radar", "east")` hands `"east"` to that mode as its setting (256 characters at most). Ours are set up as their own functions set them: `"model"` needs a model id, `"globe"` a globe's name, `"map"` takes `"network"`, `"contacts"` or nothing, the others no subject; `"scene"` draws what computers put on it through the `display` API ("A Holo Projector as a display"). `true`, or `false` and why: `"unknown_mode"`, `"bad_subject"`, `"unknown_globe"` |
| `getSource()` | the chosen readout kind's id |
| `setSource(id)` | shows a readout from now on (a bare id means ours); `true`, or `false, "unknown_source"` |
| `getSources()` | every readout kind's id, sorted |
| `pin(x, y, z)` | pins the readout to the block at that offset from the projector: a kind that reads the nearest such block (`helm`, `thruster`, `backup_core` and the other machines) reads that one only and shows nothing while it is not there, and `device` reads it in place of the projector's neighbours; kept through every change of readout until `unpin()`. `true`, or `false, "out_of_reach"` for the projector itself or a block further than `holo.sourceRange` (8) |
| `unpin()` | back to the nearest block of the kind |
| `getPin()` | `x, y, z`: the offset the readout is pinned to, or nil |
| `getSize()` | `8, 48`: how many lines and characters fit |

## Vessel Sensor (`VesselSensorPeripheral`)
A block with no setup that runs on Forge Energy: the CC track's item 10, a radar for vessels. CC finds it through the block capability, as
with the Sky Sensor. Each scan takes the config `vesselSensorFePerScan` (200 FE) from a buffer of `vesselSensorFeBuffer` (4,000), filled by
any energy mod's cable from any side (the owner's answer of 2026-11-14, "needs power"); nothing is used between scans, but on a vessel
whose rider wears a HUD Link Mk II it makes one paid scan a second for that HUD, with no computer. Read-only. It lists the vessels of its dimension within `getRange()` blocks, nearest first. The vessel the
sensor is built into is left out, and a sensor on a vessel reads from the vessel's place in the world. A vessel that has docked is part of the
station it docked with and no longer a vessel of its own, so the sensor lists the station, flagged `docked`, with the names of the vessels its
Docking Clamps hold (the owner's answer of 2026-11-14, "a docked flag from the clamp"); a clamp's own peripheral tells more. Its rangefinder,
`range()`, casts one ray for the distance to the first block in a direction, the world's or another vessel's (the owner's answer of 2026-12-13).

| Function | Returns |
|---|---|
| `scan()` | the vessels in reach, nearest first, as a list of `{ id, name, x, y, z, vx, vy, vz, speed, distance, sizeX, sizeY, sizeZ, mass, docked, dockedNames, comX, comY, comZ }`: `id` is Sable's id for the vessel and `name` its name (empty with none); `x`, `y`, `z` are blocks from the sensor to the vessel's position (x east, y up, z south); `vx`, `vy`, `vz` and `speed` are blocks a second in the same axes; `sizeX`, `sizeY`, `sizeZ` are the vessel's bounding box in the world's axes, in blocks; `mass` is its mass; `docked` is true when a vessel is docked at one of its loaded Docking Clamps, and `dockedNames` lists those vessels' names (an unnamed one as `""`), in no set order; `comX`, `comY`, `comZ` are blocks from the sensor to the vessel's centre of mass, in the same axes (`balance-cc`: the point the Helm's `getBalance()` gives as `centreWorld`), left out while Sable has no mass worked out for it. A sensor in a vessel's plot with no vessel reads an empty list. A sensor with less than `getScanCost()` in its buffer refuses with the Lua error `Out of power: a scan takes 200 FE, 50 stored` and takes nothing |
| `range(dx, dy, dz [, reach])` | the rangefinder (the owner's answer of 2026-12-13): one ray from the sensor's centre along `(dx, dy, dz)`, a direction in world coordinates (x east, y up, z south, the frame of the Helm's `getPosition()`) of any length but not zero, up to `reach` blocks (none: the config `vesselSensorRayRange`, 128; a longer reach is cut to it, and it never passes `getRange()`). `nil` when the path is clear that far, else `{ distance, x, y, z, block, vessel }`: `distance` is blocks from the sensor's centre, `x`, `y`, `z` the hit point in world coordinates, `block` the block's id and `vessel` the name of the vessel or station the block belongs to (`""` with none; `nil` for a world block, such as a rock where the generator left it; a drifting rock is a vessel and reads `void_reclaimer:drifting_rock`). It meets blocks with a collision shape, passes through the vessel the sensor is built into, and stops at chunks that are not loaded. Each ray takes the config `vesselSensorFePerRay` (20 FE; 0 makes rays free); with less in the buffer it refuses with the Lua error `Out of power: a ray takes 20 FE, 5 stored` and takes nothing. A zero direction or a `reach` not above 0 is a Lua error |
| `getRange()` | how far `scan()` reaches, the config `vesselSensorRange` (512) |
| `getEnergy()` | Forge Energy in the buffer |
| `getEnergyCapacity()` | the size of the buffer, the config `vesselSensorFeBuffer` (4,000) |
| `getScanCost()` | Forge Energy each `scan()` takes, the config `vesselSensorFePerScan` (200; 0 makes scans free) |
| `listen()`, `stopListening()` | starts and ends this computer's events from it (see "Events" at the top, and below) |

```lua
local radar = peripheral.wrap("top")
for _, v in ipairs(radar.scan()) do
  print(v.name, string.format("%.0f blocks, %.1f b/s", v.distance, v.speed))
end
```

Events, after `listen()` (the owner's answer of 2026-11-14, "a `listen()` event for vessels coming into range"). A listening sensor checks every
`vesselSensorCheckTicks` ticks (20: once a second) which vessels are in reach, as `scan()` would, and each check takes a scan's energy
(`getScanCost()`), so a listening sensor uses 10 FE/t; nobody listening, it uses nothing. The vessels in reach when the first computer listens
are what it starts from, so call `listen()` first and then `scan()` for those. A second computer that listens later hears the changes from then on.

| Event | Values | When |
|---|---|---|
| `vr_vessel_entered` | `id`, `name`, `distance` | a vessel came within `getRange()`, or a new one was made there; told at the first check that sees it, nearest first |
| `vr_vessel_left` | `id`, `name` | a vessel went out of reach, is gone, or docked (it is then part of the station, which `scan()` lists with `docked`) |
| `vr_vessel_sensor_unpowered` | `cost`, `stored` | a check was not made for want of energy; told once, then again only after a check has gone through. What changed meanwhile is told at the next check that is made |

```lua
local radar = peripheral.wrap("top")
radar.listen()
while true do
  local event, side, id, name, distance = os.pullEvent()
  if event == "vr_vessel_entered" then print((name ~= "" and name or id) .. string.format(" came in, %.0f blocks off", distance))
  elseif event == "vr_vessel_left" then print((name ~= "" and name or id) .. " left")
  elseif event == "vr_vessel_sensor_unpowered" then printError("The sensor has no power for its checks") end
end
```

## Sky Sensor (`SkySensorPeripheral`)
A block with no power and no setup: the CC track's item 7. It has no block entity, so CC finds it through the block capability, as with the
Tether Anchor. Read-only, and every reading is of the sky the player could learn by looking: the cloud the sensor sits in (not the
nearest one: finding clouds is the AI's own work), the weather its dimension has, and the Dyson Sphere. On a vessel the cloud is the one at
the vessel's place in the world.

| Function | Returns |
|---|---|
| `getCloud()` | `{ inside, kind, density }`: `inside` is true in a dust cloud, then `kind` is the dust's id (`"void_reclaimer:silicate"`) and `density` 0 to 1; outside every cloud, and anywhere but deep space, only `inside = false` and `density = 0` |
| `getWeather()` | `{ state, id, strength, secondsLeft }`: `state` is `"calm"`, `"warning"` or `"active"`; with any weather `id` is its id, `strength` 0 to 1 and `secondsLeft` the seconds until it starts (warning) or ends (active). A calm sky has only `strength = 0` and `secondsLeft = 0`. When the next weather will be picked is not told |
| `getDyson()` | `{ satellites, trusses, shellTotal, tier, shellProgress, sunlight, satellitesLaunched, satellitesWorn }`, the same table the Launch Controller's `getSphere()` gives: `satellites` is the live count, `satellitesLaunched` every one ever launched and `satellitesWorn` those that wore out |
| `listen()`, `stopListening()` | starts and ends this computer's events from it (see "Events" at the top) |

Events, after `listen()`, for the weather of the sensor's dimension (the id is the weather's, such as `"void_reclaimer:ion_storm"`):

| Event | Values after the block's name | When |
|---|---|---|
| `vr_weather_warning` | the weather's id | it is on its way and the warning has begun (not told for one a listener cancelled) |
| `vr_weather_started` | the weather's id | it has started |
| `vr_weather_ended` | the weather's id | it has ended, by itself or by the `weather stop` debug command |

```lua
local sky = peripheral.wrap("top")
sky.listen()
while true do
  local event, side, id = os.pullEvent()
  if event == "vr_weather_warning" then
    print("coming: " .. id .. " in " .. sky.getWeather().secondsLeft .. " s")
  end
end
```

## Survey Scanner (`SurveyScannerPeripheral`)
A block with no power and no setup: the CC track's item 12, the Ore Prospector's reading as a block. It has no block entity, so CC finds it
through the block capability, as with the Sky Sensor. It reads the real blocks, through any rock, in chunks that are loaded, as the module
does, but lists every ore block and every rich rock block in reach, nearest first, where the module (and the Prospecting Turtle) marks the
nearest block of each ore. Pair it with Drilling Turtles for a mining loop. After a scan the block waits `getCooldown()` seconds (the config
`surveyCooldown`, 10) before it scans again; the wait is the block's own and is not saved, so a restart ends it.

| Function | Returns |
|---|---|
| `scan()` | the ore blocks within `getRange()` blocks, nearest first, at most `getLimit()` of them, as a list of `{ x, y, z, block, distance }`: `x`, `y`, `z` are blocks from the scanner (x east, y up, z south), `block` is the block's id and `distance` its middle's distance from the scanner's. A mined block is gone from the next scan. On a vessel it is the world around the vessel's place; a scanner in a vessel's plot with no vessel reads an empty list. A scan starts the cooldown, even one that finds nothing; a scan during it is refused with the error `Cooling down: N s left` |
| `getRange()` | how far `scan()` reaches, the config `prospectorRange` (128) |
| `getLimit()` | how many blocks `scan()` lists at most, the config `surveyLimit` (64) |
| `getCooldown()` | seconds until the block may `scan()` again, 0 when it may now |

```lua
local scanner = peripheral.wrap("top")
for _, ore in ipairs(scanner.scan()) do
  print(ore.block, ore.x, ore.y, ore.z, string.format("%.1f", ore.distance))
end
```

## Matter Extractor (`MatterExtractorPeripheral`)
Draws matter out of a black hole (black holes Phase 6): the controller of a 3 x 3 x 3 casing of frame blocks (`#void_reclaimer:matter_extractor_frame`), in the middle of its near face, formed by a sneak-use. It takes Forge Energy from any side and gives none back. Once a second the server's pass reads where its vessel stands round a black hole and the share of its kind's yield it earns, drawing `blackHoles.extractorEnergyPerTick` (200) FE a tick while it works. What it earns comes out in it (Phase 6 PR 7): its kind's loot in a 9-slot output, read and moved by CC's own inventory methods on the same peripheral (`list`, `pushItems`; nothing can be put in), and its dust in a store of its own, which a Fabricator draws from as from a Dust Tank.

| Function | Returns |
|---|---|
| `isFormed()` | whether its casing is formed |
| `getEnergy()`, `getEnergyCapacity()` | Forge Energy it holds, and the most it holds (config `blackHoles.extractorEnergyBuffer`) |
| `getStanding()` | where its vessel stood at the last pass (once a second): `"orbit"`, `"held"` (held still by its Station Anchor) or `"none"`; nil when it is aboard no vessel, no black hole's pull reaches it, it is not formed, or no pass has read it yet |
| `getShare()` | the share of its black hole kind's full yield it earned at the last pass: its depth in the working band (nothing at its outer side, rising by a 1.5 power to all at the inner band's edge), times its standing (config `blackHoles.extractorOrbitShare` 2 in orbit, `extractorHeldShare` 1 held), times the share of the power it wants that it had, over the number working the same black hole; 0 when something stops it |
| `getRate()` | the loot rolls a minute it earned at the last pass: `getShare()` times its kind's `rolls_per_minute` |
| `getSharing()` | how many extractors worked the same black hole at the last pass, this one among them; 0 when something stops it |
| `getWhyNot()` | what stopped it at the last pass: `"not_formed"`, `"no_vessel"`, `"no_black_hole"`, `"not_in_orbit_or_held"`, `"yields_nothing"`, `"out_of_band"`, `"full"` (items it made wait for room in its output, or its dust store holds the most of every dust its kind gives) or `"unpowered"`; nil while it works |
| `getDust()`, `getDustCapacity()` | the dust in its store, dust kind id to amount (kinds it holds none of left out), and the most of each kind it holds (a Dust Tank's, config `dust.tankCapacity`) |
| `getWaiting()` | how many items its last rolls made that wait for room in its output: while any wait it is full and pauses, and they go in first |

## The `display` API (`DisplayApi`)
Every computer, turtle and pocket computer has a global `display` (no block beside it): a program draws on the displays its computer can reach, each a scene of named **layers** of named **objects**, through one set of calls whatever the display is. A program asks a display what it can draw (`getCapabilities()`) instead of naming its kind. In this update there are two private displays, each seen only by the player the computer counts as (see "Who placed a computer": its placer, a turtle's hand placer, a pocket computer's holder), while that player is on the server: `"world"`, the world as that player sees it, while their core carries a HUD Link Mk II (an item in `#void_reclaimer:ar_links`; nothing is drawn yet: the objects reach the player's client, and the renderer comes in a later update), and `"hud"`, the computer's own panel on the player's HUD, while their core carries any HUD Link (see "The `hud` display" below). Every Holo Projector and Video Screen on a side of the computer is a public display ("A Holo Projector as a display", "A Video Screen as a display"), and so is every monitor attached to it ("Monitors", below). Addons can add kinds of display (`display_target`, `docs/design/extension-points.md`).

| Function | Returns |
|---|---|
| `display.list()` | the names of the displays this computer can reach now, as a list: `{ "world", "hud" }` with a Mk II, `{ "hud" }` with a Mk I, `{}` without a Link, then each attached monitor by its peripheral name (`{ "hud", "right", "monitor_3" }`; "Monitors", below) |
| `display.get(name)` | a handle on the display, or `nil` and `"no_display"` when this computer reaches none by that name; for `"world"` or `"hud"` out of reach, a third value says why: `"no_player"`, `"player_offline"`, `"no_mk2"` (the world) or `"no_link"` (the HUD) |

A handle keeps working once got: if the display can no longer be reached (the Mk II left the core), each change says why. Every handle has the same core:

| Function | Returns |
|---|---|
| `getType()` | its kind, as its `display_target` id: `"void_reclaimer:world"`, `"void_reclaimer:hud"`, `"void_reclaimer:holo_projector"`, `"void_reclaimer:video_screen"` |
| `getCapabilities()` | `{ dimensions, kinds, frames, units, events, public }`; the world's: `dimensions = 3`, `kinds = { "box", "sphere", "cylinder", "line", "arrow", "text", "mesh", "block", "item", "feed" }`, `frames = { "world", "body", "head", "vessel" }`, `units = { "blocks" }`, `events = { "display_look", "display_click" }`, `public = false` |
| `getSize()` | its size, or `nil` where it has none: the world's is `nil`, the HUD's `{ rows, gauges }` |
| `getLimits()` | the world's: `{ objects, triangles, layers, rate, distance }`; the HUD's below |
| `setLayer(name[, options])` | makes the layer, or changes the options given; options left out keep their values (a new layer: in the world, at 0, 0, 0, unturned, scale 1, shown). `frame`: `"world"` (`x, y, z` world coordinates), `"body"` (an offset from the player, turning with the body's yaw), `"head"` (an offset that turns with the look) or `"vessel"` (`vessel`, a vessel's `id` as the Vessel Sensor gives it, by default the vessel the computer is on; `vessel = false` goes back to that; `x, y, z` in the vessel's blocks). `yaw`, `pitch`, `roll` in degrees, `scale`, `shown` (`false` hides the layer and keeps it). `keepPlace`, `keepTurn`, `keepWorld` (booleans, false): when the call moves an existing layer to another frame (another word, `"body"` to `"head"`, another vessel), the layer stays where it is in the world (`keepPlace`), keeps how it is turned in the world (`keepTurn`) or both (`keepWorld`), worked out from where the player's body, head or the vessel is at that moment; a place or turn the call gives wins, field by field; with no frame change, or on a layer the call makes, a keep does nothing, and without one a frame change keeps the layer's numbers, read in the new frame. Its scale is kept. `false` and `"unsupported"` (a frame the display does not list), `"no_vessel"` (a vessel's frame on a computer on no vessel, or a keep whose old or new vessel is not in the player's world), `"too_many_layers"`, `"bad_layer"` (an option of the wrong type, a place past 30,000,000, a scale not above 0 or past 512), `"unnamed"`, `"bad_name"` (over 32 characters) |
| `put(layer, id, object)` | puts the object in the layer, or in place of the one of that id. `"unsupported"` (a `kind` the display does not list), `"no_such_layer"`, `"full"`, `"too_many_triangles"`, `"bad_object"`, `"unnamed"`, `"bad_name"` |
| `putAll(layer, objects)` | puts every object of `objects`, a table of id to object table (`{ fuel = { ... }, status = { ... } }`), in the layer as one `put` each would, but as **one change** toward the rate and checked whole: `true`, or `false`, why and the first refused id in id order, with nothing changed (`false, "taken", "zz"`). An empty table is `true` and counts nothing. More objects than the display keeps in one call (the world's `objects`, the HUD's `layers`) is `false, "too_many_objects"`, and an `"unsupported"` kind is `false, "unsupported", id`: neither counted. A key that is not a string or a value that is not a table is an error. One change, checked whole, nothing changed on a refusal and no id on a refusal of the whole call (`"too_fast"`, a reach's word) hold for the built-in displays (`"world"`, `"hud"`); an addon's display may put each object as its own `put` until it says otherwise (`DisplayTarget.putAll`) |
| `remove(layer, id)` | takes the object out of the layer; `"no_such_layer"`, `"no_such_object"` |
| `removeLayer(name)` | takes the layer away with its objects; `"no_such_layer"` |
| `clear()` | takes everything this computer drew on the display away |

Each change gives `true`, or `false` and why; with no player the why is `"no_player"`, `"player_offline"`, or `"no_mk2"` for the world (a Mk I counts for the HUD, not the world) and `"no_link"` for the HUD, and `"unsupported"` comes first, before the display is asked. An object keeps its `layer, id` through every change. The world's objects go when the computer stops, reboots, unloads or breaks, when it stops counting as the player's, when the Mk II leaves the core and when the player leaves; never saved. A layer in the world's frame is drawn in whatever world the player is in. Each computer may keep 256 objects (`cc.arShapes`), 8,192 triangles (`cc.arTriangles`: a box, line or block counts 12, an arrow 24, a cylinder 64, a sphere 192, text, an item or a feed 2, a mesh its own) and 64 layers (`cc.arGroups`), and make 20 changes a second (`cc.arRate`, counted over the server's last 20 ticks, refused ones too but not `"unsupported"`; `clear()` is never counted). Objects farther than 512 blocks from the player are not drawn (`cc.arDistance`). An object already there can always change into one no bigger.

A world object is a table: `kind` and its own fields, places in its layer's frame; a field left out takes its default (places 0, sizes 1).
- `box`: centre `x, y, z`, `w, h, d`. `sphere`: `r`. `cylinder`: `r, h`, standing along its layer's up.
- `line` and `arrow`: from `x, y, z` to `x2, y2, z2`, `width` (0.1); an arrow's head is at the far end.
- `text`: `text` (1 to 64 characters, drawn plain), `size` (0.5 blocks tall), facing the viewer.
- `mesh`: `triangles`, a list of nine numbers a triangle (its corners' `x, y, z`).
- `block`: a ghost block, `id` (such as `"minecraft:oak_stairs"`) and `state` (`{ facing = "north", half = "top" }`). `item`: a ghost item, `id` and `size` (0.5).
- `feed`: a Hull Camera's picture on a flat panel: `camera` (the camera's id, as `getId()` gives it: a whole number from 1, needed), `w` (1.6 blocks wide; as high as the picture, 9 to 16 of its width), centred on `x, y, z` and standing in its layer's `x, y` plane. Its picture faces the layer's `-z`: seen the right way round looking along the layer's `+z`, as a head layer looks, so `{ kind = "feed", camera = 4, z = 2 }` in a `"head"` layer hangs two blocks ahead of the eyes; turn the layer (`yaw`) to face it elsewhere. Its back is dark. It is drawn as a Video Screen draws: the live picture while the camera is loaded on the player's game, within 32 blocks of them and in view, and among the 4 live feeds the player's game keeps (`cameraFeeds.liveFeeds`, shared with the screens, the nearest first); else the camera's SENSOR picture, tagged "SENSOR"; with neither, "CAMERA 4" on the dark panel. Any id may be named, a camera not loaded too; `colour` tints the picture, `alpha` fades it.
- Every kind: `colour` (`0xRRGGBB`, `"#RRGGBB"` or a dye name; white), `alpha` (0 to 1: 0.5 for a block or item, else 1), `through` (drawn through blocks; false: hidden behind them) and `interact` (false; true: the player can look at it and click it, below).

Sizes, radii, widths, text and item sizes, a feed's width and a layer's scale are above 0 and at most 512; a field of the wrong type, no `kind`, an alpha outside 0 to 1 or text past 64 characters is `"bad_object"`, not cut.

```lua
-- A green box round the docking port of the ship this computer is on, with a label over it
local world, why = display.get("world")
if not world then print("No AR: " .. why) return end
world.setLayer("port", { frame = "vessel", x = 4, y = 2, z = -6 })
world.put("port", "frame", { kind = "box", w = 3, h = 3, d = 1, colour = "lime", alpha = 0.4 })
local ok, why = world.put("port", "label", { kind = "text", y = 2.5, text = "Dock here" })
if not ok then print("AR: " .. why) end
-- Docked: the marker follows the body from here on, without a jump
world.setLayer("port", { frame = "body", keepWorld = true })
```

**Look and click.** An object put with `interact = true` hears the player it is drawn for. When that player's look lands on one (the nearest, if several; one that is not `through` only when no block is in front of it), the computer that drew it gets `display_look, "world", layer, id, player, x, y, z`: the player's name and where the look met the object, in its layer's frame (the layer's place, turn and scale undone). When the look moves to another object it gets another; when it leaves all of this computer's objects, `display_look, "world", nil, nil, player`. When the player presses use (right-click) while looking at one, `display_click, "world", layer, id, player, x, y, z`, and the click does nothing else in the world. Holding use down clicks again about four times a second, as vanilla's use key repeats, so a program that toggles something on a click should ignore a click that comes within a third of a second of the last one. Only the player the computer draws for counts, as far as objects are drawn (`cc.arDistance`); the server checks each look and click against what it knows, so a look is a few ticks late at most, and a few a second at most.

```lua
-- A button floating by the airlock: click it to cycle the doors
local world = display.get("world")
world.setLayer("ui", { x = 120, y = 64, z = -40 })
world.put("ui", "cycle", { kind = "box", w = 1, h = 0.5, d = 0.1, colour = "orange", interact = true })
while true do
  local _, name, layer, id, player = os.pullEvent("display_click")
  if name == "world" and id == "cycle" then redstone.setOutput("back", not redstone.getOutput("back")) end
end
```

### Mirroring a layer
`display.mirror(layer, { names })` shows a layer of one display on others too: the first name is the display that owns the layer (it must have made it), the rest are its mirrors. From then on every `setLayer`, `put`, `putAll`, `remove` and `removeLayer` of the layer on its own display reaches each mirror as well; a frame a mirror does not take is left out there (a projector's layer in the world: at its `x, y, z` in the world frame), and `keepPlace`, `keepTurn` and `keepWorld` move the owner's layer only.

| Function | Returns |
|---|---|
| `display.mirror(layer, { names })` | `true`; a display already showing the layer is left as it is. `false, "no_such_layer"` when the first display has no such layer. A Lua error, naming the display, when a name reaches no display (monitors take no mirrors yet), a display has the other dimensions (a 3D layer on the HUD), the layer is private and the display public, the display already has its own layer of that name, or the display refuses the layer (a kind it does not draw, its limits, its rate): no new mirror is kept, nothing is left half shown |
| `display.unmirror(layer[, { names }])` | ends the layer's mirrors on the displays named, or on every display, taking the layer off each: `true`, or `false`, why and the display that kept it (its own layer from then on) |

A change through a mirror's own handle to the mirrored layer is `false, "mirrored"` (change it on its own display); a `removeLayer` there ends that mirror. A `clear()` of the owning display takes the layer off its mirrors too, and a `clear()` of a mirror ends the mirrors on it. When a mirror refuses a later change (its rate, a limit, a kind it does not draw), the owner keeps the change, the mirror ends and the layer leaves that display, and the call is a Lua error naming it. A display whose rate refuses that removal too (or a refused `mirror`'s roll-back) keeps the layer as its own, which the error says: the program can take it off there itself. A layer is private unless made with `public = true`, and a private layer never reaches a public display (a projector); a public one may reach a private one. A look or click on a mirrored object is the display's own event, naming the display the player looked at. A layer its own display let go by itself (the Mk II left the core, the projector was broken) is gone from its mirrors too at your next call on it, and `mirror` says `no_such_layer`: make it again first, with `public = true` if it had that. Mirrors are never saved: a reboot forgets them, as it forgets the layers.

```lua
-- One status layer on the projector on top, mirrored on the player's world view
local top = display.get("top")
top.setLayer("status", { public = true, y = 1 })
top.put("status", "fuel", { kind = "box", w = 0.2, h = 1, d = 0.2, colour = "lime" })
display.mirror("status", { "top", "world" })
top.put("status", "fuel", { kind = "box", w = 0.2, h = 0.5, d = 0.2, colour = "orange" }) -- both change
```

### A Holo Projector as a display
A Holo Projector on a side of the computer is a display named by that side, as `peripheral.getNames()` gives it (`"top"`, `"left"`, ...): `display.list()` lists it and `display.get("top")` gives its handle (one reached through a wired modem is not listed yet). Its scene is seen by everyone near, so it is **public**: a layer is made only with `public = true`, and a `setLayer` that would make or keep a private one is `false, "private"`. The projector's own functions and modes stay as they are: the scene is drawn only while its mode is `scene` (`setMode("scene")`); layers put in another mode are kept and drawn once it is.

| Function | Returns |
|---|---|
| `getType()` | `"void_reclaimer:holo_projector"` |
| `getCapabilities()` | `dimensions = 3`, `kinds = { "box", "sphere", "cylinder", "line", "arrow", "text", "feed" }`, `frames = { "projector" }`, `units = { "blocks" }`, `events = {}`, `public = true` |
| `getSize()` | `{ x = 4, y = 4, z = 4, scale }`: the box a scene is meant for, in the projector's blocks, and the projector's scale; `nil` once the projector has left the computer's side |
| `getLimits()` | `{ objects, triangles, layers, rate }`, the world's numbers (`cc.arShapes`, `cc.arTriangles`, `cc.arGroups`, `cc.arRate`): objects, triangles and layers for each computer on each projector, the rate for each computer over all its projectors |

A layer's frame is `"projector"` (the only one; any other is `"unsupported"`): its `x, y, z` are blocks from the top of the projector's beam (`setHeight`), turned with the block's facing and grown with `setScale`. `yaw`, `pitch`, `roll`, `scale` and `shown` are the world's. The scene is never saved: it goes when the computer stops or reboots, when the projector leaves its side or unloads, and with `clear()`; a program redraws it.

A `feed` (a Hull Camera's picture, as on the world) is shown only from a camera on the projector's own vessel (the ship or station grid it is built into), since everyone near sees it: `put` or `putAll` of one is `false, "no_vessel"` on a projector in the plain world and `false, "not_aboard"` for a camera on another vessel, in the plain world or not loaded (two cameras of one id, a copy: each must be aboard). A feed already put whose camera leaves the vessel (broken, unloaded, split off) shows "CAMERA n" on its dark panel until it is back. It counts toward the player's live feeds as a Video Screen does.

```lua
local holo = display.get("top")
holo.setLayer("sign", { public = true, y = 1 })
holo.put("sign", "box", { kind = "box", w = 0.6, h = 0.6, d = 0.6, colour = "cyan", alpha = 0.6 })
holo.put("sign", "label", { kind = "text", text = "Dock 3", y = 0.8, size = 0.3 })
peripheral.wrap("top").setMode("scene")
```

### A Video Screen as a display
A Video Screen on a side of the computer is a display named by that side, as `peripheral.getNames()` gives it (`"top"`, `"left"`, ...): `display.list()` lists it and `display.get("top")` gives a handle on the **whole joined screen** it is part of, whichever of its screens the computer touches (one reached through a wired modem is not listed yet). Everyone near sees a screen, so it is **public**: a layer is made only with `public = true`, and a `setLayer` that would make or keep a private one is `false, "private"`, as on a projector. What a program draws lies over the screen's picture (its camera's live or SENSOR picture, or "NO FEED" or "CAMERA n"), never in place of it; the screen's own `getFeed` and `setFeed` stay as they are, and a `feed` object is `"unsupported"`: the screen already shows its own.

| Function | Returns |
|---|---|
| `getType()` | `"void_reclaimer:video_screen"` |
| `getCapabilities()` | `dimensions = 2`, `kinds = { "text", "rect", "line", "gauge" }`, `frames = { "screen" }`, `units = { "pixels", "0..1" }`, `events = {}`, `public = true` |
| `getSize()` | `{ width, height, wide, high }`: the joined screen in pixels (32 to a screen each way: one screen is 32 by 32, the biggest, 8 by 6, 256 by 192) and in screens; `nil` once the screen has left the computer's side |
| `getLimits()` | `{ objects, layers, rate }`, the world's numbers (`cc.arShapes`, `cc.arGroups`, `cc.arRate`): objects and layers for each computer on each joined screen, the rate for each computer over all its screens |
| `setLayer(name, options)` | as above, with `public = true` needed to make a layer; `frame` (`"screen"`, the only one), `units` (`"pixels"`, the default, or `"0..1"`), `x, y` (the layer's offset, in its units), `shown` |

Places count from the joined screen's **top-left corner, x to the right and y down**, as a monitor's cells do. In `"pixels"` a place or size is the screen's pixels, 32 to a screen; in `"0..1"` a place or size along x is a share of the joined screen's width and along y of its height (`x = 1` is its right edge), and a text's `size` and a line's `width` are shares of its height. Places and sizes are at most 1,024 either way, sizes above 0; what falls off the screen is cut away, a line's `width` is held to the joined screen's shorter side, and a text is drawn only where it starts on the screen and fits its height, cut at its right edge.
- `text`: `text` (1 to 64 characters; formatting codes are taken out) from its top-left corner `x, y`, `size` high (9 pixels, the font's own line, left out), in `colour` (white), on `background` (left out: none).
- `rect`: `x, y, w, h` (1 each left out), filled with `colour` (white), or only its edge, one pixel wide, with `fill = false`.
- `line`: from `x, y` to `x2, y2`, `width` wide (one pixel left out), in `colour` (white).
- `gauge`: a bar from `x, y`, `w` long and `h` high (9 pixels left out), filled by `value` (0 to 1, held to that range) in `colour` (lime) over `background` (grey), with `label` written over it in `textColour` (white).
- Every kind: `alpha` (0 to 1; 1). Colours as on the Holo Projector: `0xRRGGBB`, `"#RRGGBB"` or a dye name such as `"cyan"`.

A field of the wrong type, a place or size out of range, an alpha outside 0 to 1, or text empty or past 64 characters is `"bad_object"`; a field a kind does not know is left alone. Layers stack in the order they were made, objects in the order they were put (one put in place of another keeps its place), the computers in the order each first drew; every text is drawn over every shape. A computer may keep 256 objects (`cc.arShapes`) in 64 layers (`cc.arGroups`) on each joined screen and make 20 changes a second over all its screens (`cc.arRate`, refused ones too, `"unsupported"` not); at most 16 computers draw on one joined screen, and a 17th is `"full"`. The scene is never saved: it goes when the computer stops or reboots, when no screen of the joined screen is on its side any more, when the joined screen joins another screen or is cut (a screen broken or placed beside it), and with `clear()`; a program redraws it.

```lua
-- A docking board over the camera picture on the screen above this computer
local screen = display.get("top")
screen.setLayer("dock", { public = true, units = "0..1" })
screen.put("dock", "title", { kind = "text", text = "DOCK 3", x = 0.04, y = 0.05, size = 0.12, colour = "lime", background = "black" })
screen.put("dock", "aim", { kind = "rect", x = 0.4, y = 0.35, w = 0.2, h = 0.3, fill = false, colour = "orange" })
screen.put("dock", "fuel", { kind = "gauge", x = 0.04, y = 0.85, w = 0.5, h = 0.1, value = 0.72, label = "Fuel 72%" })
```

### The `hud` display
`display.get("hud")` draws on the computer's own panel on the HUD of the player it counts as, while their core carries a HUD Link (either Mk). Each computer gets its own panel on the right of the HUD, titled with its label (or "Computer #12"), its lines over its gauges, in row and slot order with gaps closed; the panels of several computers stack. `getCapabilities()` is `dimensions = 2`, `kinds = { "text", "gauge", "feed" }`, `frames = { "panel" }`, `units = { "rows" }`, `events = {}`, `public = false`. `getSize()` is `{ rows, gauges }` (16 and 8: `cc.hudLines`, `cc.hudGauges`). `getLimits()` is `{ rows, gauges, layers, rate, waypoints, mostWaypoints }`, and while the computer can draw `rowsUsed`, `gaugesUsed` and `waypointsUsed` over all its player's computers; `layers` is one for each row and gauge (24).

- `text`: a panel line: `text` (`""` left out; cut past 48 characters), `colour` (the HUD's own left out), at `row` (1 to 16).
- `gauge`: a bar: `label` (cut past 24), `value` (0 left out; held to 0 to 1), `colour`, at `slot` (1 to 8).
- `feed`: a Hull Camera's picture under the panel's gauges, as wide as the program area (at most 140 pixels) and 9 to 16 as high: `camera` (the camera's id, a whole number from 1, needed). One a panel: a second `feed` object of this computer is `"taken"`; it takes no row, slot or `y`, and counts toward no line or gauge. On the HUD it counts as watched wherever the camera is, so it goes live before any screen, among the player's 4 live feeds (`cameraFeeds.liveFeeds`); over them, or with the camera not loaded on the player's game, the SENSOR picture or "CAMERA n", as a Video Screen shows.
- Either may give `y` from 0 to 1 down the display in place of its `row` or `slot`: 0 is the first, 1 the last, between them the nearest (`y = 0.5` is row 9 of 16). Neither: the first. Both: `"bad_object"`.
- A row or slot past the display, or a `y` outside 0 to 1: `"no_such_line"` or `"no_such_gauge"`. A row (or slot) another object of this computer holds, in any layer, a hidden one too: `"taken"` (the earlier keeps it; `remove` it first). Every other kind is `"unsupported"`, never drawn as something else.
- All of one player's computers share 16 lines and 8 gauges (`cc.hudLines`, `cc.hudGauges`): a new line or gauge past that gives `"too_many_lines"` or `"too_many_gauges"`; an object already there can always change.
- A layer's options are `frame` (`"panel"`, the only one) and `shown`: `setLayer(name, { shown = false })` takes its lines and gauges off the HUD and keeps them; `shown = true` puts them back, refused whole with `"too_many_lines"` or `"too_many_gauges"` if they no longer fit. `removeLayer` takes a layer away; `clear` takes the computer's whole panel.
- A computer may make 10 changes a second (`cc.hudRate`), counted over the server's last 20 ticks, refused ones too but not `"unsupported"`; past it a change gives `"too_fast"` and nothing is drawn. `clear()` and the reads are never counted. A `putAll` is one change however many lines and gauges it puts, so a program can refresh its whole panel several times a second.
- Text is plain (formatting codes are taken out): lines at most 48 characters, labels 24, the title 32; the HUD cuts a longer one with "...". Colours as on the Holo Projector: `0xRRGGBB`, `"#RRGGBB"` or a dye name such as `"cyan"`.
- A panel is never saved: it goes, with the computer's layers, when its computer stops, reboots, unloads or breaks, when the computer stops counting as that player's, when the Link comes out and when the player leaves.

Waypoints are the player's saved data, not scene objects. A program's waypoints are the player's own saved waypoints, made by the computer (source `void_reclaimer:computer/<id>`): shown on the HUD, never a place a jump drive jumps to, counting toward the player's 32 (`jump.mostMarks`), and at most 16 over all the player's computers (`cc.hudWaypoints`). A program reads every waypoint of its player but changes and removes only its own computer's. The HUD's handle has:

| Function | Returns |
|---|---|
| `addWaypoint(name, x, y, z[, colour])` | a waypoint in this computer's dimension, shown on the HUD, or this computer's own of that name moved (keeping its show switch). `false` and `"name_taken"` (the player's or another computer's), `"unnamed"`, `"bad_position"` (past 30,000,000 or not a number), `"too_many_waypoints"`, `"full"` |
| `removeWaypoint(name)` | removes one this computer made; `"not_yours"`, `"no_such_waypoint"` |
| `showWaypoint(name, shown)` | shows or hides one this computer made on the HUD; `"not_yours"`, `"no_such_waypoint"` |
| `getWaypoints()` | every waypoint of the player: a list of `{ name, x, y, z, dimension, colour, shown, source, mine }`, `mine` for this computer's; or `nil` and why |

```lua
-- A fuel panel and a waypoint at the depot
local h, no, why = display.get("hud")
if not h then print("No HUD: " .. (why or no)) return end
h.setLayer("reactor")
h.put("reactor", "state", { kind = "text", row = 1, text = "Reactor online" })
h.put("reactor", "cargo", { kind = "text", row = 2, text = "Cargo 3/8" })
h.put("reactor", "fuel", { kind = "gauge", slot = 1, label = "Fuel", value = 0.82, colour = "lime" })
h.addWaypoint("Depot", 120, 64, -340, "orange")
local ok, why = h.put("reactor", "dock", { kind = "text", row = 3, text = "Docked" })
if not ok then print("HUD: " .. why) end
```

### Moving a program off the old `hud` global
Until this update every computer also had a global `hud` that drew on the same panel. It is gone, with no stand-in: a program that still calls it stops with CC's own error, "attempt to index global 'hud' (a nil value)". Each old call and its `display` form (`h` is `display.get("hud")`, `layer` a layer made with `h.setLayer(layer)`, `id` a name the program picks for the line or gauge):

| `hud` | `display` |
|---|---|
| `hud.isLinked()` | `display.get("hud")`: a handle, or `nil, "no_display", why` (`"no_player"`, `"player_offline"`, `"no_link"`) |
| `hud.setLine(n, text[, colour])` | `h.put(layer, id, { kind = "text", row = n, text = text, colour = colour })` |
| `hud.setLine(n, nil)` | `h.remove(layer, id)` |
| `hud.setLines({ ... }[, colour])` | one `h.putAll(layer, { l01 = { kind = "text", row = 1, text = ... }, l02 = { ... }, ... })` with the same ids each time: it replaces the lines in place as one change, and is refused whole, keeping the old lines; only a list that shrinks needs an `h.remove(layer, id)` of each id past its end |
| `hud.setGauge(n, label, value[, colour])` | `h.put(layer, id, { kind = "gauge", slot = n, label = label, value = value, colour = colour })` |
| `hud.setGauge(n, nil)` | `h.remove(layer, id)` |
| `hud.clear()` | `h.clear()` |
| `hud.addWaypoint(name, x, y, z[, colour])` | `h.addWaypoint(name, x, y, z[, colour])` |
| `hud.removeWaypoint(name)` | `h.removeWaypoint(name)` |
| `hud.showWaypoint(name, shown)` | `h.showWaypoint(name, shown)` |
| `hud.getWaypoints()` | `h.getWaypoints()` |
| `hud.getLimits()` | `h.getLimits()`: `rows`, `rowsUsed` for `lines`, `linesUsed`; the rest by the same names, and `layers`. `hud.getLimits()` worked without a Link; `display.get("hud")` is nil without one, so the limits can't be read before a Link is fitted |

### Monitors
CC: Tweaked's own Monitors and Advanced Monitors are displays too: `display.list()` names each one attached to the computer (beside it or on a wired network) by its peripheral name, after the displays above, and `display.get(name)` gives a handle with the same core. A file in the ROM's autorun (`/rom/autorun/void_reclaimer_display.lua`, with the module `vr.display`) adds them as the computer starts: it keeps each monitor's scene in Lua and draws it with the monitor's own `blit` after each change, sending only the rows the change altered (every row when the monitor's size changed and after `clear()`). `term`, `peripheral.wrap` and the monitor's own calls are left as they are, so a program that never calls `display` draws as it always has; one that does finds the monitor's cursor and colours where it left them, but its own text under the scene is drawn over at the next change. A monitor is public (anyone near sees it), so **a layer must be made public** to reach one.

| Function | Returns |
|---|---|
| `getType()` | `"computercraft:monitor"` |
| `getCapabilities()` | `dimensions = 2`, `kinds = { "text", "rect", "line", "gauge" }`, `frames = { "cells" }`, `units = { "cells", "0..1" }`, `events = { "display_click" }`, `public = true` |
| `getSize()` | `{ width, height }` in cells now (after the monitor's own `setTextScale`), or `nil` once it is gone |
| `getLimits()` | `{ objects = 256, layers = 64 }`, for each computer's scene on each monitor; no rate |
| `setLayer(name, options)` | as above, with `public = true` needed to make a layer (`false, "private"` without it, and for `public = false` on one made public); `frame` (`"cells"` only), `units` (`"cells"`, the default, or `"0..1"`), `x, y` (the layer's offset, in its units), `shown` |
| `putAll(layer, objects)` | as above: the batch is checked whole (an unsupported kind first, then each object in id order; one refused, nothing changes, `false`, why and its id), drawn once; more than 256 is `"too_many_objects"` |

Places in `"cells"` count from `1, 1` at the top left, as `term.setCursorPos` does, and are cut down to whole cells; in `"0..1"` a place is the share of the monitor's width or height (`1` is the last cell) and a size the share of its cells, at least one. A place left out is the top left corner; sizes are 1. Places and sizes are at most 1,024 either way, and what falls off the monitor is not drawn.
- `text`: `text` (1 to 64 characters) from `x, y`, in `colour` (white), on `background` (left out: the cell keeps what is under it).
- `rect`: `x, y, w, h`, filled with `colour` (white), or only its edge with `fill = false`.
- `line`: from `x, y` to `x2, y2`, the cells it crosses in `colour` (white).
- `gauge`: a bar one cell tall from `x, y`, `w` long, filled by `value` (0 to 1, held to that range) in `colour` (lime) over `background` (gray), with `label` written over it in `textColour` (white).
- Colours are CC's sixteen: a number from `colours` (`colours.red`), its name or the dye's (`"lightBlue"`, `"light_blue"`, `"grey"`), and any other `0xRRGGBB` or `"#RRGGBB"` is drawn as the nearest colour of the monitor's palette. Unlike on `hud` and `world`, a number from `colours` is CC's colour here (`colours.red`, 16384, is red, where they read it as `0x004000`), and `"lightBlue"` and `"grey"` are names only here. A `circle`, `marker` or any 3D kind is `"unsupported"`.

Layers stack in the order they were made, objects in the order they were put (one put in place of another keeps its place); the ground is black. The refusals are the core's words (`"unsupported"`, `"bad_layer"`, `"bad_object"`, `"unnamed"`, `"bad_name"`, `"no_such_layer"`, `"no_such_object"`, `"full"`, `"too_many_layers"`), with `"private"` and `"detached"`: a change to a monitor no longer attached, or to one that goes away or re-forms while it is drawn, is refused and its scene is forgotten. A computer's scenes last until it stops or reboots; the monitor keeps the last picture drawn. Two computers drawing on one monitor each draw their own scene over the other's.

**A touch is a `display_click`.** When a player right-clicks a monitor, CC queues its own `monitor_touch` as always; when the touched cell shows an object this computer put on that monitor, a `display_click` is queued after it: `display_click, name, layer, id, player, x, y`, with the monitor's peripheral name, the layer and id of the object on that cell, `player` always `nil` (a monitor cannot know who touched it) and the cell. The object is the topmost on the cell, as drawn: the last layer made over earlier ones, the last object put over earlier ones; a hidden layer is not there to touch, and a `rect` with `fill = false` is only its edge. A touch on no object, or on a monitor this computer never drew on, is only the `monitor_touch`. One touch is one click, however many of the computer's programs and coroutines are waiting for events. A program waiting for `os.pullEvent("display_click")` hears it too.

```lua
-- A button: the monitor beside this computer turns its light on and off
local name = peripheral.getName(peripheral.find("monitor"))
local board = display.get(name)
board.setLayer("buttons", { public = true })
local on = false
local function button() board.put("buttons", "light", { kind = "text", x = 2, y = 2, text = on and "[ ON ]" or "[ OFF ]", colour = on and "lime" or "red" }) end
button()
while true do
  local _, touched, _, id = os.pullEvent("display_click")
  if touched == name and id == "light" then on = not on button() end
end
```

```lua
-- A status board on the monitor beside this computer
local name = peripheral.getName(peripheral.find("monitor"))
local board = display.get(name)
board.setLayer("status", { public = true })
board.put("status", "frame", { kind = "rect", w = 18, h = 5, colour = "blue", fill = false })
board.put("status", "title", { kind = "text", x = 3, y = 2, text = "Dust tank", colour = "yellow" })
board.put("status", "dust", { kind = "gauge", x = 3, y = 4, w = 14, value = 0.72, label = "72%" })
```

## Blocks with no peripheral
Every block of ours that keeps state has a peripheral on this page, or a line here saying why it has none (the owner's answer of
2026-11-30, n1201a-x-core-peripherals). `EveryBlockEntityHasAPeripheralOrAReasonTest` reads this list: a block entity type with neither
a peripheral nor a line here fails it, and so does a line here for a block that has a peripheral after all. Each line names the block
entity type's id.

- **Dense Core** (`dense_core`): it keeps nothing of its own. Every Dense Core pulls the same, always on, by the config (`gravity.denseCoreRadius`, `gravity.denseCoreStrength`), so it has nothing to read that a turtle can't already learn by finding the block.
- **Dome Glass** (`dome_glass`): a window that keeps which block of its dome it is and the colour a dye gave it; it does nothing and changes nothing by itself, as a Viewport, which has no peripheral either.
- **Dust** (`dust`): a pool of poured dust; it keeps only its kind, which shows in its colour, and holds one bucket always; a computer moves dust through a pump into a Dust Tank, whose peripheral reads it (row `n1221i-dust-pour-cc`).
- **Floating Clutter** (`floating_clutter`): a small thing to look at; it keeps nothing, and its block entity is only there to be drawn.
- **Engine Bell** (`engine_bell`): a look; it keeps nothing and glows as the vessel's thrusters push, and each thruster's own peripheral reads that.
- **Relic Core** (`relic_core`): it keeps which kind of logs its wreck holds, and nothing shows that until a log is decoded; a computer that read it would tell the wreck's story before the player had found it.
- **Relic Locker** (`relic_locker`): a chest of the wreck's finds, so CC's own inventory functions (`list`, `pushItems`, `pullItems`) already reach it, and it has nothing else to read or set.
- **Stowage** (`stowage`): what a Crew Locker, a Medicine Cabinet, a Parts Shelf and a Cargo Crate hold. They are chests, so CC's own inventory functions (`list`, `pushItems`, `pullItems`) reach them, and they have nothing else to read or set.

## Turtle upgrades
- **Drilling Turtle** (the Mechanical Drill, `data/void_reclaimer/computercraft/turtle_upgrade/mechanical_drill.json`): craft a turtle with a Mechanical Drill in the grid, as with any tool. `turtle.dig()` then breaks asteroid rock and ore, which no other turtle tool can, and the block comes out whole into the turtle's inventory: no dust is refunded and no body energy is spent, since a turtle has no body and no dust meter. Each block dug burns 1 of the turtle's fuel (the entry's `fuel`; the upgrade type is `void_reclaimer:fuelled_tool`, CC's own tool with a fuel cost): a turtle with less gets `false, "Out of fuel"` from `turtle.dig()` and digs nothing, a dig that breaks nothing costs nothing, and an attack is free. With CC's `need_fuel` off, or on a creative turtle, digging is free. Any other fake player holding a tool module is let dig the same way (a Create deployer is one; not tried). The tool is the module the fake player holds in its hand (`Drilling.canDig`); a player holding the same item digs nothing.

- **Prospecting Turtle** (the Ore Prospector, `data/void_reclaimer/computercraft/turtle_upgrade/ore_prospector.json`; type `void_reclaimer:ore_prospector`, registered in CC's own registry of turtle upgrade types by `CCCompat.registerUpgradeTypes`): craft a turtle with an Ore Prospector in the grid. A peripheral then sits on the side the module is on (`peripheral.wrap("left")`, type `void_reclaimer:ore_prospector`). A turtle has no energy meter, so each scan burns the turtle's fuel instead: 10 (the config `prospectorTurtleFuel`), even for a scan that finds nothing; a turtle with less gets the error `Out of fuel` and no scan. With CC's `need_fuel` off, or on a creative turtle, it is free.

| Function | Returns |
|---|---|
| `scan()` | the nearest block of each ore within `getRange()` blocks, through any rock, nearest first, as a list of `{ x, y, z, block, distance }`: `x`, `y`, `z` are blocks from the turtle (x east, y up, z south), `block` is the ore's id and `distance` its middle's distance from the turtle's. It reads the real blocks, so a mined vein is gone, and only chunks that are loaded. On a vessel it is the world around the vessel's place; a turtle in a vessel's plot with no vessel reads an empty list (and pays nothing). Each scan burns `getScanFuel()` of the turtle's fuel; short of it, the error `Out of fuel` |
| `getRange()` | how far `scan()` reaches, the config `prospectorRange` (128) |
| `getScanFuel()` | what one `scan()` burns of the turtle's fuel: the config `prospectorTurtleFuel` (10), or 0 for a turtle that needs no fuel |
| `getFacing()` | which compass way the turtle faces, in the world axes `scan()`'s marks are in: `"north"` (−z), `"east"` (+x), `"south"` (+z) or `"west"` (−x), or nil when it faces none of them. On a vessel it is the way the turtle faces in the world, from the vessel's turn, so it is nil on a vessel turned off every compass way (more than about 18 degrees from true). It burns no fuel, but it reads the vessel's live state, so it runs on the server's thread as `scan()` does and each call waits for the server's tick. The `mine` program goes by it. Run on a real turtle aboard a vessel turned a quarter, a half and three quarters, 35 degrees and tipped on its side (`CCTurtleGameTests`, `docs/progress/prospector-turn-gt.md`) |

- **Dust Collecting Turtle** (the Cloud Collector, `data/void_reclaimer/computercraft/turtle_upgrade/dust_collector.json`; type `void_reclaimer:dust_collector`, registered in CC's own registry of turtle upgrade types by `CCCompat.registerUpgradeTypes`): craft a turtle with a Cloud Collector in the grid. It is a tool, not a peripheral, and its action is **`turtle.attack()`** (`attackUp()`, `attackDown()` too; `turtle.dig()` does nothing with it, so a pickaxe on the other side still digs): the turtle scoops the dust cloud it sits in into the **Dust Tank** the call faces (the tank the Fabricator draws from, so a Dust Tank beside the turtle is the store). A scoop is the cloud's density at the turtle's place times the config `dustCollectorTurtleScoop` (0.4 dust at full density, about a dust a second at a turtle's pace; the owner's answer of 2026-11-16, it was 0.2), of the cloud's own kind, and burns the config `dustCollectorTurtleFuel` (1) of the turtle's fuel (none for a turtle that needs no fuel). It answers `true`, or `false` and why: `Not in a dust cloud`, `No Dust Tank there`, `The tank has no room for it` (a tank takes the whole scoop or none of it), `Out of fuel`; a failed scoop costs nothing. Read what the tank holds with CC's `peripheral.wrap` of the tank (`getDust()` on the Dust Tank). On a vessel the cloud is the one at the vessel's place in the world.

- **Cortex Pocket Computer** (the Cortex, `data/void_reclaimer/computercraft/pocket_upgrade/cortex.json`; type `void_reclaimer:cortex`, registered in CC's own registry of pocket upgrade types by `CCCompat.registerUpgradeTypes`): craft a CC pocket computer with a Cortex in the grid (CC's own recipe; the Cortex comes from the Replicator). The computer then has a peripheral on its back (`peripheral.find("void_reclaimer:cortex")`) that reads the body that holds it: the AI's own, never anything that flies it or changes it. Held by anything but a player (a lectern, a dropped computer, a block), every function but `isHeld()` gives the error `The cortex is not held by a body`. A computer in a parked Remote Shell's pack does not tick, so it reads nothing there.

- **Salvage Turtle** (the Salvage Tool, `data/void_reclaimer/computercraft/turtle_upgrade/salvage_tool.json`; type `void_reclaimer:salvage_tool`, registered in CC's own registry of turtle upgrade types by `CCCompat.registerUpgradeTypes`): craft a turtle with a Salvage Tool in the grid. It is a tool, not a peripheral: **`turtle.dig()`** (`digUp()`, `digDown()`) on a block of `#void_reclaimer:salvageable` takes it apart, with no drop, as the player's Salvage Tool does. The dust it refunds (half of the block's Replicator cost, the config `salvageRefund`) goes into a **Dust Tank touching the turtle** on any side but the one it digs, the first with room for all of it (down, up, north, south, west, east); a turtle has no dust of its own. What the block kept beside its own item (a Relay's ion shields) drops where it stood (`Salvage.letsGoOf`). A Data Core is cut out of its wreck whole into the turtle's inventory (into the world beside it when that is full). The dig burns the config `salvageTurtleFuel` (1) of fuel, none for a turtle that needs no fuel. It answers `true`, or `false` and why: `Nothing to salvage here` (so a pickaxe on the other side digs what is not salvageable), `Unbreakable block detected` (a claim's veto of a player's break), `No Dust Tank with room for the dust`, `Out of fuel`, `It keeps items no mod can read` (a Relic Locker or another block that keeps stacks of a mod that has gone: taken apart, they would be lost, so it is left for a pickaxe or a player, whose break drops it carrying them), `Its item carries what it keeps` (a block whose own item comes out of its loot carrying what it holds, such as a filled shulker box a pack tagged salvageable: left for a pickaxe or a player in the same way); a failed dig changes nothing. A block that refunds nothing needs no tank.

| Function | Returns |
|---|---|
| `isHeld()` | whether a player body holds the computer now |
| `getEnergy()` | `{ energy, capacity, fraction, lowPower }`: the HUD meter's numbers, `fraction` 0 to 1 |
| `getDust()` | `{ kinds, total, capacity }`: `kinds` maps each kind's id to how much the body holds (0 for a kind it holds none of; a kind an addon took away is kept), `capacity` is the most one kind holds |
| `getPosition()` | `{ x, y, z }`: where the body is in the world; on a vessel, the vessel's place in the world. `nil` in a vessel's plot with no vessel loaded there |
| `getCloud()` | the Sky Sensor's cloud table for the body's place: `{ inside, kind, density }` (`kind` only when inside) |
| `getBody()` | `{ size, scale, mass, massBudget, overloaded, coreTier, maxHealth, energyCapacity, dustCapacity, slots, maxSpeed, acceleration, docked, hudLink }` (`docked`, the size class of the body docked in it as its core, only while one is; `hudLink`, whether a working core carries a HUD Link, any core of a body with more than one, the docked body's in a frame): `maxSpeed` in blocks a second, `acceleration` in blocks a second each second |
| `getWeather()` | the Sky Sensor's weather table for the dimension the body is in: `{ state, id, strength, secondsLeft }` (`state` is `"calm"`, `"warning"` or `"active"`; a calm sky has only `strength = 0` and `secondsLeft = 0`; `secondsLeft` counts to the start while it warns, to the end once it is here) |
| `getParts()` | what is fitted to the body, by item id: `{ coreSocket, sections, modules, activeTool }`: `sections` maps each socket's id to its section's item id, `modules` is a list of `{ socket, kind, index, item }` (an empty mount is left out; sorted by socket, then kind, then index), `activeTool` is the index of the tool module in use. Which parts there are, not what they do |
| `getGravity()` | the gravity on the body, as `space/GravityAt` adds it up (fields and spins capped together at normal gravity, a black hole and Mag Boots on top): `{ x, y, z, value, sources }`, `x`, `y`, `z` along the world's axes and `value` its length, in shares of normal gravity; `sources` a list of `{ kind, from, x, y, z, value }`, one for each source that pulls there, `kind` one of `"field"` (a Gravity Generator's or an addon's), `"asteroid"` (a big asteroid's own), `"spin"` (a spinning vessel's), `"black_hole"` and `"boots"` (the body's Mag Boots while they hold it), `from` the id of the vessel it comes from (`""` for none). All 0 and an empty list where nothing pulls |
| `getOrbit()` | the orbit the body's Orbital Computer reads (a module carrying the Orbital Computer fitted, the Gravimeter's upgrade), the ship it rides first, as the HUD's readout does: aboard a vessel (at its Helm's seat, on its deck, in its frame) that the server last judged round a black hole the body has found, that vessel's orbit, from its middle and velocity at that look (once a second); else the body's own, round the black hole that pulls it, the one the HUD's readout names (the nearest across the plane, if its pull reaches the body), when the body has found it. A table with that black hole's `x`, `y`, `z`, `kind`, `edge` and `reach` and the body's (or the ship's) `distance` from its middle (the Helm's `getOrbit()` names), `speed` and `circularSpeed` (the speed of a circle where it is), `closest` and `farthest`, its passes in blocks out from the edge (under 0 when it meets the edge), `period`, the seconds a lap takes, `returns` (it comes round again: its farthest pass within the reach, its closest outside the edge), `noReturn`, the point of no return for the body's thrust in blocks from the middle (never inside the edge nor past the reach; for a ship, whose thrust is not modelled, always the edge), `dipsNoReturn` (its closest pass lies on or inside it; for a ship, whether it meets the edge), and `burn`, the speed to add for a circle here: `{ prograde, radial, size, seconds, x, y, z }`, `prograde` over 0 to speed up and under 0 to slow down, `radial` over 0 outward, `size` its length, `seconds` at the body's thrust now (never for a ship: its thrust is not modelled), and `x`, `y`, `z` the same change along the world's axes; and `ship`, true when the table is the ridden vessel's, false when it is the body's. Left out when infinite: `farthest` for a path that is not bound (one that would leave were the pull everywhere), `period` for one that does not come round (`returns` false; the Helm's `getOrbit()` gives its `period` whenever bound), `seconds` with no thrust. Otherwise `nil` and why: `no_orbital_computer`, `low_power`, `nowhere` (in a vessel's plot with no vessel loaded there) or `no_black_hole`. The body's velocity is how far it went a tick over the last few ticks (a ship's carrying included), in blocks a second, and its place the middle of its box in the world in the middle of those ticks, where that speed belongs. Space weather does not hide it, and it draws no energy |

## Coming next
Item upgrades: the Dust Collector and Salvage Tool turtle upgrades, and a Dust Sensor pocket computer upgrade, each as its own step (CC track, item 3).
