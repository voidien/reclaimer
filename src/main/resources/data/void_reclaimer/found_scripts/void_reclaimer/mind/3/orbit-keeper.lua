-- orbit-keeper
--
-- Saved with the log called "Watch". The mind that kept this left no name. They set it to watch one dark place and gave
-- it a station close enough to read, and a station that close is always falling.
--
-- An orbit is only falling and missing. The miss is the whole of the art, and it slips: every push I made to stay put
-- changed the next lap, and I kept the count. This is the count. It reads the orbit the Helm tells, says how near the
-- edge each lap goes, and says so when that gets too near. With "burn" it does what I did by hand: it waits for the far
-- side of the lap, where the speed is least and a push does the most, and burns forward until the closest pass stands
-- clear again. Then it lets go of the Helm. I never held it a second longer than I had to.
--
-- You need: a computer on the vessel, beside its Helm or on a wired modem, and a black hole the vessel has found and
-- is within the pull of. Outside every pull the Helm has no orbit to tell, and this says so.
--
-- Use:   orbit-keeper             look every 5 seconds, say the orbit when it changes, warn when the closest pass is near the edge
--        orbit-keeper 10          look every 10 seconds
--        orbit-keeper burn        also burn to lift the closest pass when it is near the edge
--
-- "Near" is under three tenths of an edge radius outside the black hole's inner band, where a passing hull's blocks break
-- (the Helm tells how far out that band reaches), and a burn lifts the closest pass to six tenths outside it.
-- A burn flies the Helm: a pilot who sits down takes it back, and Ctrl+T lets go of it. The parking hold stops an
-- orbit, because it holds the vessel still while nobody sits: turn it off first, with helm.setParked(false).

local NEAR = 0.3       -- a closest pass under this many edge radii outside the inner band is near it
local TARGET = 0.6     -- a burn lifts it to this many outside the band: a little past NEAR, so it does not flicker on the line
local STEP = 0.5       -- seconds between looks while this flies the Helm
local MOST_BURN = 90   -- seconds of burning before it gives up
local MOST_WAIT = 600  -- seconds in all, waiting for the far side of the lap included, before it gives up

local every, burn = 5, false
for _, word in ipairs({ ... }) do
  if word == "burn" then
    burn = true
  elseif tonumber(word) then
    every = math.max(1, math.floor(tonumber(word)))
  else
    printError("orbit-keeper: I do not know \"" .. word .. "\". Use: orbit-keeper [burn] [seconds]")
    return
  end
end

local helm = peripheral.find("void_reclaimer:helm")
if not helm then
  printError("orbit-keeper: no Helm found. Put this computer beside one, or on its wired network.")
  return
end
if not helm.isOnShip() then
  printError("orbit-keeper: this Helm is not built into a ship, so it has no orbit to keep.")
  return
end

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

local function howLong(seconds)
  if seconds < 1 then return "less than a second" end
  seconds = math.floor(seconds)
  if seconds < 60 then return plural(seconds, "second") end
  local minutes = math.floor(seconds / 60)
  if minutes < 60 then return plural(minutes, "minute") .. " " .. plural(seconds % 60, "second") end
  return plural(math.floor(minutes / 60), "hour") .. " " .. plural(minutes % 60, "minute")
end

local function blocks(n)
  return tostring(math.floor(n + 0.5))
end

-- "void_reclaimer:small" is a small black hole
local function kindName(id)
  local name = tostring(id):match(":(.+)$") or tostring(id)
  return (name:gsub("_", " "))
end

-- how far out the inner band reaches, in blocks: where a passing hull's blocks break
local function band(o)
  return o.innerBand or o.edge * 2
end

-- the closest pass a keeper wants to stay over, and the one a burn lifts to, in blocks from the middle
local function nearLine(o)
  return band(o) + NEAR * o.edge
end

local function targetLine(o)
  return band(o) + TARGET * o.edge
end

local function describe(o)
  local clear
  if o.periapsis >= band(o) then
    clear = blocks(o.periapsis - band(o)) .. " clear of the inner band"
  elseif o.periapsis >= o.edge then
    clear = blocks(band(o) - o.periapsis) .. " inside the inner band"
  else
    clear = blocks(o.edge - o.periapsis) .. " inside the edge"
  end
  local name = kindName(o.kind)
  if o.bound then
    return ("Round the %s black hole: closest pass %s blocks (%s), farthest %s, a lap in %s."):format(
      name, blocks(o.periapsis), clear, blocks(o.apoapsis), howLong(o.period))
  elseif o.radialSpeed < 0 then
    return ("Falling past the %s black hole, not bound: closest pass %s blocks (%s)."):format(name, blocks(o.periapsis), clear)
  end
  return ("Leaving the %s black hole: not bound, flying out at %.1f blocks a second against an escape speed of %.1f."):format(
    name, o.speed, o.escapeSpeed)
end

-- why the vessel cannot burn, or nothing if it can
local function whyNot()
  -- each call to the Helm takes a tick, so the Helm has looked again by the third
  local thrusters = helm.getThrusterCount()
  for _ = 1, 2 do
    if thrusters > 0 then break end
    thrusters = helm.getThrusterCount()
  end
  if thrusters == 0 then return "the vessel has no thruster" end
  if helm.getTranslation().forward <= 0 then return "no thruster pushes the vessel forward" end
  local supplies = helm.getSupplies()
  if supplies.fuel <= 0 and supplies.energy <= 0 then return "the thrusters have no fuel or power" end
end

-- A Helm nobody flies counts no thruster, no fuel and no push: it only looks at the vessel. So the check takes the Helm first, as the
-- burn will (its dampener off, so nothing brakes the orbit), and lets go again when the vessel cannot burn.
local function cannotBurn()
  if helm.getPilot() then return "a pilot sits at the Helm" end
  helm.setDampener(false)
  local why = whyNot()
  if why then pcall(helm.clearInput) end
  return why
end

-- The burn. A prograde push never lowers the closest pass, and lifts it most on the far side of the lap, so it pushes
-- only there and only with the nose along the way the vessel goes. Returns why it stopped (nothing when the closest pass
-- is clear), the last orbit it saw and the seconds it burned. It never lets go of the Helm: lift does, whatever happens.
local function burnLoop()
  local burned, waited, now = 0, 0, nil
  helm.setDampener(false)
  helm.faceVelocity()
  while true do
    if not helm.hasControl() then return "it lost the Helm (a pilot sat down, or a clamp took the vessel)", now, burned end
    now = helm.getOrbit()
    if not now then return "the vessel left the pull", nil, burned end
    if now.periapsis >= targetLine(now) then return nil, now, burned end
    if burned >= MOST_BURN then return "the closest pass was still low after " .. howLong(burned) .. " of burning", now, burned end
    if waited >= MOST_WAIT then return "the far side of the lap did not come in " .. howLong(waited), now, burned end
    local v = helm.getVelocity()
    local lined = v.speed > 0.1 and v.surge >= v.speed * 0.95
    local far = not now.semiMajorAxis or now.distance >= now.semiMajorAxis * 0.98
    if lined and far then
      helm.setInput(1, 0, 0, 0, 0, 0)
      burned = burned + STEP
    else
      helm.setInput(0, 0, 0, 0, 0, 0)
    end
    helm.faceVelocity()
    waited = waited + STEP
    sleep(STEP)
  end
end

local function lift(o)
  local began = o.periapsis
  local ok, why, now, burned = pcall(burnLoop)
  -- always let go, Ctrl+T included: a Helm left to a script that is gone holds the vessel still, and that ends the orbit
  pcall(helm.clearAutopilot)
  pcall(helm.clearInput)
  if not ok then error(why, 0) end
  if why then
    print(("The burn stopped: %s. The closest pass is %s blocks. It will not burn again until the closest pass has been clear of the inner band."):format(
      why, blocks(now and now.periapsis or began)))
  else
    print(("Closest pass lifted from %s to %s blocks in %s of burning. The Helm is let go."):format(
      blocks(began), blocks(now.periapsis), howLong(burned)))
  end
end

print(("Watching the orbit every %s. Hold Ctrl+T to stop.%s"):format(plural(every, "second"), burn and " It will burn to lift the closest pass." or ""))
if helm.isParked() then
  print("The Helm's parking hold is on: it holds the vessel still while nobody sits, and that stops an orbit. helm.setParked(false) turns it off.")
end

local lastLine, pulled, warned, tried, refused = nil, nil, false, false, nil
while true do
  local o = helm.getOrbit()
  if not o then
    if pulled ~= false then print("Clear of every pull.") end
    pulled, lastLine, warned, tried, refused = false, nil, false, false, nil
  else
    pulled = true
    local line = describe(o)
    if line ~= lastLine then
      print(line)
      lastLine = line
    end
    -- only a closest pass still to come is a danger: an orbit that is leaving has passed its own
    local near = (o.bound or o.radialSpeed < 0) and o.periapsis < nearLine(o)
    if near and not warned then
      if o.periapsis > band(o) then
        print(("Careful: the closest pass is only %s blocks outside the inner band, where a passing hull's blocks break."):format(blocks(o.periapsis - band(o))))
      elseif o.periapsis > o.edge then
        print(("Careful: the closest pass dips %s blocks into the inner band: every lap breaks hull blocks."):format(blocks(band(o) - o.periapsis)))
      else
        print("Careful: the closest pass is inside the edge, and the edge keeps what crosses it.")
      end
    elseif warned and not near then
      print("The closest pass is clear of the inner band again.")
    end
    warned = near
    if not near then tried, refused = false, nil end
    if near and burn and not tried then
      local why = cannotBurn()
      if why then
        if why ~= refused then print("It cannot burn: " .. why .. ".") end
        refused = why
      else
        refused, tried = nil, true
        lift(o)
      end
    end
  end
  sleep(every)
end
