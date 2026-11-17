-- here: where this computer stands: the vessel, the place, the way the nose points, the speed, the black hole near and the cloud.
-- Void Reclaimer. Run it beside a Helm, or on a pocket computer fitted with a Cortex that a body holds; with both, the Helm tells of
-- the ship and the Cortex adds the cloud. Places are blocks east (x), up (y) and south (z) in the world.

local helm = peripheral.find("void_reclaimer:helm")
local cortex = peripheral.find("void_reclaimer:cortex")
if cortex and not cortex.isHeld() then
  cortex = nil
end
if not helm and not cortex then
  printError("No Helm or Cortex found. Put this computer beside a Helm, or fit a Cortex to a pocket computer a body holds.")
  return
end

-- The id without its namespace: void_reclaimer:ice is "ice".
local function short(id)
  return (tostring(id):gsub("^[^:]*:", ""))
end

local lines = {}
local function add(...)
  lines[#lines + 1] = string.format(...)
end

local onShip = helm and helm.isOnShip()
if helm then
  if onShip then
    local name = helm.getVesselName() or "with no name"
    if helm.isDocked() then
      local station = helm.getDockedTo()
      add("Vessel %s, docked%s", name, station and (" to " .. station) or "")
    else
      add("Vessel %s", name)
    end
  else
    add("Helm on no ship")
  end
end

-- Nothing in a vessel's plot with no vessel loaded there.
local at
if helm then
  at = helm.getPosition()
else
  at = cortex.getPosition()
end
if at then
  add("At %.0f %.0f %.0f", at.x, at.y, at.z)
else
  add("At nowhere in the world")
end

if onShip then
  local attitude = helm.getAttitude()
  add("Heading %.0f, nose %+.0f from level", attitude.heading, attitude.pitch)
  add("Speed %.1f blocks a second", helm.getVelocity().speed)
end

if helm then
  -- Nearest first.
  local hole = helm.getBlackHoles()[1]
  if hole then
    local far = hole.distance and string.format(", %.0f blocks away", hole.distance) or ""
    local pulls = hole.distance and hole.distance <= hole.reach and ", it pulls here" or ""
    add("Black hole %s%s%s", short(hole.kind), far, pulls)
  else
    add("Black hole none found")
  end
end

if cortex then
  local cloud = cortex.getCloud()
  if cloud.inside then
    add("Cloud %s, %.0f%% thick", short(cloud.kind), cloud.density * 100)
  else
    add("Cloud none")
  end
end

textutils.pagedPrint(table.concat(lines, "\n"))
