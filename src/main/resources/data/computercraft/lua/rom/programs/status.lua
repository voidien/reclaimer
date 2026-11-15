-- status: what a pocket computer's Cortex reads of the body that holds it: energy, dust, place, the cloud and the body.
-- Void Reclaimer. Run it on a pocket computer fitted with a Cortex. Places are blocks east (x), up (y) and south (z) in the world.

local cortex = peripheral.find("void_reclaimer:cortex")
if not cortex then
  printError("No Cortex found. Fit a Cortex to this pocket computer.")
  return
end
if not cortex.isHeld() then
  printError("status: no body holds this computer.")
  return
end

-- The id without its namespace: void_reclaimer:metallic is "metallic".
local function short(id)
  return (tostring(id):gsub("^[^:]*:", ""))
end

local lines = {}
local function add(...)
  lines[#lines + 1] = string.format(...)
end

local energy = cortex.getEnergy()
add("Energy %.0f of %.0f (%.0f%%)", energy.energy, energy.capacity, energy.fraction * 100)
if energy.lowPower then
  add("  LOW POWER")
end

local dust = cortex.getDust()
add("Dust %.1f, up to %.0f of each", dust.total, dust.capacity)
local kinds = {}
for kind in pairs(dust.kinds) do
  kinds[#kinds + 1] = kind
end
table.sort(kinds)
for _, kind in ipairs(kinds) do
  add("  %-10s %7.1f", short(kind), dust.kinds[kind])
end

-- Nothing in a vessel's plot with no vessel loaded there.
local at = cortex.getPosition()
if at then
  add("At %.0f %.0f %.0f", at.x, at.y, at.z)
else
  add("At nowhere in the world")
end

local cloud = cortex.getCloud()
if cloud.inside then
  add("Cloud %s, %.0f%% thick", short(cloud.kind), cloud.density * 100)
else
  add("Cloud none")
end

local body = cortex.getBody()
add("Body %s, scale %.2f", short(body.size), body.scale)
add("Mass %.1f of %.1f%s", body.mass, body.massBudget, body.overloaded and " OVERLOADED" or "")
add("Core mark %.0f, %.0f health", body.coreTier, body.maxHealth)
add("Speed up to %.1f, %.1f faster each second", body.maxSpeed, body.acceleration)

textutils.pagedPrint(table.concat(lines, "\n"))
