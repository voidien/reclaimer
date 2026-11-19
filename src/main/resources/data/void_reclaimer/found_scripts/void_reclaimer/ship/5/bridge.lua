-- bridge
--
-- Saved with the log called "The Lots", beside the clerk's board. This one comes from the other side of the square: one of the
-- forty who drew a place, and went up.
--
-- Nobody had said the town would be the first thing we lost sight of. I stood the first watch at the Helm because I could not
-- sleep, and found that a ship tells everything it knows to anyone who asks, all the time, and that nobody on the bridge had
-- asked. This asks. It reads the Helm and writes what a watch needs on a Holo Projector: who has the Helm, how fast and which
-- way, what is left to burn, how hard the hull is pulled, what the autopilot was told, what pulls, and how far the dock is. It writes again only when a line
-- has changed, and a line that has nothing to say is left off.
--
-- You need: a computer on the vessel, beside its Helm or joined to it by a wired modem, and a Holo Projector beside the
-- computer or on the same network. It only reads. It never touches the Helm's controls, so a pilot, an autopilot or another
-- program keeps the ship.
--
-- Use:   bridge             write the board every 2 seconds
--        bridge 10          every 10 seconds
--
-- It calls the library every computer has in its ROM (require "vr").
--
-- I drew the lot to go. Someone had to watch the instruments, and I was the one who looked at them.

local vr = require "vr"

local every = tonumber((...)) or 2
if every < 1 then every = 1 end

local helm = peripheral.find("void_reclaimer:helm")
if not helm then
  printError("bridge: no Helm found. Put this computer beside one, or on its wired network.")
  return
end
if not helm.isOnShip() then
  printError("bridge: this Helm is not built into a ship, so there is no bridge to read.")
  return
end
local board = peripheral.find("void_reclaimer:holo_projector")
if not board then
  printError("bridge: no Holo Projector on this network")
  return
end
local rows, width = board.getSize()
rows, width = rows or 8, width or 48

-- "void_reclaimer:small_hole" is a small hole, and "faceDirection" is face direction
local function words(text)
  local name = tostring(text):match(":(.+)$") or tostring(text)
  name = name:gsub("_", " "):gsub("%u", function(letter) return " " .. letter:lower() end)
  return name
end

local COMPASS = { "north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest" }

local function compass(heading)
  return COMPASS[math.floor(((heading % 360) + 22.5) / 45) % 8 + 1]
end

local function whole(n)
  return math.floor(n + 0.5)
end

-- who has the Helm, in the order that decides it: a clamp, a pilot in the chair, a computer's input, a lost computer, the parking hold
local function state()
  if helm.isDocked() then
    local station = helm.getDockedTo()
    return station and ("Docked to " .. station) or "Docked"
  end
  local pilot = helm.getPilot()
  if pilot then return "Flown by " .. pilot end
  if helm.getInput() then return "Flown by a computer" end
  if helm.isHoldingAfterScriptLoss() then return "Holding still: its computer was lost" end
  if helm.isParked() then return "Parked, nobody at the Helm" end
  return "Nobody at the Helm"
end

local function supplies()
  local thrusters = helm.getThrusterCount()
  if thrusters == 0 then return "No thrusters" end
  local have = helm.getSupplies()
  local parts = {}
  local fuel = vr.percent(have.fuel, have.fuelCapacity)
  if fuel then parts[#parts + 1] = "fuel " .. fuel end
  local energy = vr.percent(have.energy, have.energyCapacity)
  if energy then parts[#parts + 1] = "energy " .. energy end
  local text = vr.plural(thrusters, "thruster")
  if #parts > 0 then text = text .. ": " .. table.concat(parts, ", ") end
  return text
end

local function autopilot()
  local command = helm.getAutopilot()
  if not command then return nil end
  local text = "Autopilot: " .. words(command.command)
  if command.x then
    if command.command == "holdPosition" then
      text = text .. (" at %s, %s, %s"):format(vr.group(command.x), vr.group(command.y), vr.group(command.z))
    else
      text = text .. (" along %.1f, %.1f, %.1f"):format(command.x, command.y, command.z)
    end
  end
  return text
end

local function blackHole()
  local hole = helm.getBlackHoles()[1]
  if not hole then return nil end
  local away = hole.distance and (vr.plural(whole(hole.distance), "block") .. " off, ") or ""
  return ("Black hole: %s, %sreach %s"):format(words(hole.kind), away, vr.group(hole.reach))
end

local function orbit()
  local now = helm.getOrbit()
  if not now then return nil end
  local lap
  if now.bound then
    lap = "lap " .. vr.howLong(now.period)
  elseif now.radialSpeed < 0 then
    lap = "falling in"
  else
    lap = "leaving"
  end
  local edge = now.periapsis < now.edge and "INSIDE edge " or "edge "
  return ("Orbit: %s, closest %s, %s%s"):format(lap, vr.group(now.periapsis), edge, vr.group(now.edge))
end

-- what the blocks feel, in g: the pull this tick, and the load that wears them against the load they hold; nothing to say while nothing pulls
local function gforce()
  local g = helm.getG()
  if g.reading < 0.05 and g.load < 0.05 then return nil end
  local text = ("G %.1f, load %.1f"):format(g.reading, g.load)
  if g.limit <= 0 then return text end
  text = text .. (" of %.0f"):format(g.limit)
  if g.load >= g.limit * 0.8 then text = text .. ", ease off" end
  return text
end

local function dock()
  local way = helm.getApproach()
  if not way then return nil end
  local why = "ready"
  if not way.ready then
    if not way.powered then why = "no signal"
    elseif not way.faceClear then why = "face blocked"
    else why = "not lined up" end
  end
  return ("Dock: %s, %s out, %s"):format(way.station or "a clamp", vr.plural(whole(way.distance), "block"), why)
end

local function lines()
  local list = {}
  local name = helm.getVesselName()
  list[1] = name and ("THE BRIDGE: " .. name) or "THE BRIDGE"
  list[2] = state()
  local speed, attitude = helm.getVelocity(), helm.getAttitude()
  list[3] = ("Speed %.1f blocks/s, heading %.0f (%s)"):format(speed.speed, attitude.heading, compass(attitude.heading))
  list[4] = supplies()
  -- a line with nothing to say is nil, and a list with a nil in it ends early: each is asked by itself
  for _, ask in ipairs({ gforce, autopilot, blackHole, orbit, dock }) do
    local line = ask()
    if line then list[#list + 1] = line end
  end
  local out = {}
  for i = 1, math.min(#list, rows) do out[i] = list[i]:sub(1, width) end
  return out
end

print(("Writing the board every %s. Hold Ctrl+T to stop."):format(vr.plural(every, "second")))
local last
while true do
  local ok, now = pcall(lines)
  if not ok then
    -- Ctrl+T reaches a call as an error; it still ends the program
    if tostring(now):find("Terminated", 1, true) then error("Terminated", 0) end
    pcall(board.setLines, { "THE BRIDGE", "The Helm is gone." })
    printError("bridge: the Helm went away (" .. tostring(now) .. ")")
    return
  end
  local text = table.concat(now, "\n")
  if text ~= last then
    board.setLines(now)
    last = text
  end
  sleep(every)
end
