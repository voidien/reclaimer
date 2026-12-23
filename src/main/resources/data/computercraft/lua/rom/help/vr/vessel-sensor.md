# Vessel Sensor

A block with no setup that runs on Forge Energy: the CC track's item 10, a radar for vessels. CC finds it through the block capability, as
with the Sky Sensor. Each scan takes the config `vesselSensorFePerScan` (200 FE) from a buffer of `vesselSensorFeBuffer` (4,000), filled by
any energy mod's cable from any side; nothing is used between scans, but on a vessel
whose rider wears a HUD Link Mk II it makes one paid scan a second for that HUD, with no computer. Read-only. It lists the vessels of its dimension within `getRange()` blocks, nearest first. The vessel the
sensor is built into is left out, and a sensor on a vessel reads from the vessel's place in the world. A vessel that has docked is part of the
station it docked with and no longer a vessel of its own, so the sensor lists the station, flagged `docked`, with the names of the vessels its
Docking Clamps hold; a clamp's own peripheral tells more. Its rangefinder,
`range()`, casts one ray for the distance to the first block in a direction, the world's or another vessel's.

- `scan()`: the vessels in reach, nearest first, as a list of `{ id, name, x, y, z, vx, vy, vz, speed, distance, sizeX, sizeY, sizeZ, mass, docked, dockedNames, comX, comY, comZ }`: `id` is Sable's id for the vessel and `name` its name (empty with none); `x`, `y`, `z` are blocks from the sensor to the vessel's position (x east, y up, z south); `vx`, `vy`, `vz` and `speed` are blocks a second in the same axes; `sizeX`, `sizeY`, `sizeZ` are the vessel's bounding box in the world's axes, in blocks; `mass` is its mass; `docked` is true when a vessel is docked at one of its loaded Docking Clamps, and `dockedNames` lists those vessels' names (an unnamed one as `""`), in no set order; `comX`, `comY`, `comZ` are blocks from the sensor to the vessel's centre of mass, in the same axes (`balance-cc`: the point the Helm's `getBalance()` gives as `centreWorld`), left out while Sable has no mass worked out for it. A sensor in a vessel's plot with no vessel reads an empty list. A sensor with less than `getScanCost()` in its buffer refuses with the Lua error `Out of power: a scan takes 200 FE, 50 stored` and takes nothing
- `range(dx, dy, dz [, reach])`: the rangefinder: one ray from the sensor's centre along `(dx, dy, dz)`, a direction in world coordinates (x east, y up, z south, the frame of the Helm's `getPosition()`) of any length but not zero, up to `reach` blocks (none: the config `vesselSensorRayRange`, 128; a longer reach is cut to it, and it never passes `getRange()`). `nil` when the path is clear that far, else `{ distance, x, y, z, block, vessel }`: `distance` is blocks from the sensor's centre, `x`, `y`, `z` the hit point in world coordinates, `block` the block's id and `vessel` the name of the vessel or station the block belongs to (`""` with none; `nil` for a world block, such as a rock where the generator left it; a drifting rock is a vessel and reads `void_reclaimer:drifting_rock`). It meets blocks with a collision shape, passes through the vessel the sensor is built into, and stops at chunks that are not loaded. Each ray takes the config `vesselSensorFePerRay` (20 FE; 0 makes rays free); with less in the buffer it refuses with the Lua error `Out of power: a ray takes 20 FE, 5 stored` and takes nothing. A zero direction or a `reach` not above 0 is a Lua error
- `getRange()`: how far `scan()` reaches, the config `vesselSensorRange` (512)
- `getEnergy()`: Forge Energy in the buffer
- `getEnergyCapacity()`: the size of the buffer, the config `vesselSensorFeBuffer` (4,000)
- `getScanCost()`: Forge Energy each `scan()` takes, the config `vesselSensorFePerScan` (200; 0 makes scans free)
- `listen()`, `stopListening()`: starts and ends this computer's events from it (see "Events" at the top, and below)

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

- `vr_vessel_entered`: `id`, `name`, `distance`; a vessel came within `getRange()`, or a new one was made there; told at the first check that sees it, nearest first
- `vr_vessel_left`: `id`, `name`; a vessel went out of reach, is gone, or docked (it is then part of the station, which `scan()` lists with `docked`)
- `vr_vessel_sensor_unpowered`: `cost`, `stored`; a check was not made for want of energy; told once, then again only after a check has gone through. What changed meanwhile is told at the next check that is made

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
