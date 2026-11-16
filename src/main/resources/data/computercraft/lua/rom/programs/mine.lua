-- mine: a turtle with an Ore Prospector and a drill or pickaxe walks to the nearest ore it can see, digs it, and goes on to the next, then walks back.
-- Void Reclaimer. A turtle has no position of its own (no GPS in the void), so it keeps one by dead reckoning: it counts every step it takes from where it began,
-- and comes home by undoing them. The way back is the way it dug, so it never needs more fuel than it counted.
--
-- mine [word] [count] [north|east|south|west]
--   word     only ore with this in its name ("mine iron"); without one, the nearest ore of any kind
--   count    how many blocks to dig at most (default 8)
--   compass  which way the turtle faces. The Ore Prospector knows it (getFacing), and then a word given is not needed and loses to it. When it does
--            not (a vessel turned off a compass way), the word given is used; without one the turtle works it out itself: one step, and a scan again.
--
-- It stops when it has dug what was asked, when nothing more is in reach, when its last slot is taken, when it meets something it cannot break, or
-- when the fuel left would only just get it home. Each scan burns fuel too (the prospector's own cost); it counts that as well.

local COMPASS = { north = 0, east = 1, south = 2, west = 3 }
-- Offsets are world axes: x east, y up, z south. Compass 0..3 turns right as the turtle's own turnRight does.
local WORLD = { [0] = { 0, -1 }, [1] = { 1, 0 }, [2] = { 0, 1 }, [3] = { -1, 0 } }
-- The turtle's own axes, from where it began: a ahead, b to its right, u up. Headings 0..3 turn right; 4 is up and 5 is down.
local MOVE = { [0] = { 1, 0, 0 }, [1] = { 0, 1, 0 }, [2] = { -1, 0, 0 }, [3] = { 0, -1, 0 }, [4] = { 0, 0, 1 }, [5] = { 0, 0, -1 } }
local DEFAULT_COUNT = 8
-- A dig burns fuel on a Drilling Turtle, and the datapack says how much: the first one teaches the real cost, and until then this much is kept back.
local UNKNOWN_DIG = 8

local word, count, given
for _, arg in ipairs({ ... }) do
  local lower = arg:lower()
  if COMPASS[lower] then
    given = COMPASS[lower]
  elseif tonumber(arg) then
    count = math.max(1, math.floor(tonumber(arg)))
  elseif not word then
    word = arg
  else
    printError("mine: one word at most. Use: mine [word] [count] [north|east|south|west]")
    return
  end
end
count = count or DEFAULT_COUNT

if not turtle then
  printError("mine: this is not a turtle. Use a turtle with an Ore Prospector and a drill or pickaxe.")
  return
end
local prospector = peripheral.find("void_reclaimer:ore_prospector")
if not prospector then
  printError("mine: this turtle has no Ore Prospector. Craft one into it, with a drill or pickaxe on the other side.")
  return
end

local function fuel()
  local level = turtle.getFuelLevel()
  if level == "unlimited" then return math.huge end
  return level
end

local function plural(n, name)
  return n .. " " .. name .. (n == 1 and "" or "s")
end

local function unwrap(err)
  return (tostring(err):gsub("^[^:]*:%d+: ", ""))
end

-- Where the turtle is, in its own axes from the start, which way it faces, and the steps it took to get here (a step and its undoing cancel).
local pos = { 0, 0, 0 }
local face = 0
local trail = {}
local digCost, learned = 0, false
local walked = 0

-- what one dig is taken to burn: the real cost once a dig has shown it, the reserve until then
local function dc()
  return learned and digCost or UNKNOWN_DIG
end

local function opposite(d)
  if d == 4 then return 5 end
  if d == 5 then return 4 end
  return (d + 2) % 4
end

local function turnTo(h)
  local diff = (h - face) % 4
  if diff == 1 then
    turtle.turnRight()
  elseif diff == 2 then
    turtle.turnRight()
    turtle.turnRight()
  elseif diff == 3 then
    turtle.turnLeft()
  end
  face = h
end

local function detect(d)
  if d == 4 then return turtle.detectUp() end
  if d == 5 then return turtle.detectDown() end
  return turtle.detect()
end

local function inspect(d)
  if d == 4 then return turtle.inspectUp() end
  if d == 5 then return turtle.inspectDown() end
  return turtle.inspect()
end

local function dig(d)
  if d == 4 then return turtle.digUp() end
  if d == 5 then return turtle.digDown() end
  return turtle.dig()
end

local function walk(d)
  if d == 4 then return turtle.up() end
  if d == 5 then return turtle.down() end
  return turtle.forward()
end

-- why a dig failed: "fuel", "tool" (nothing to dig with) or "blocked" (it cannot break that)
local function digFailure(err)
  err = tostring(err)
  if err:find("Out of fuel", 1, true) then return "fuel" end
  if err:find("No tool", 1, true) then return "tool" end
  return "blocked"
end

-- Digs through whatever is in the way, noting what a dig burns the first time, and learns nothing a Prospecting Turtle without a drill could not.
local function clear(d)
  local before = fuel()
  local ok, err = dig(d)
  if not ok then return false, digFailure(err) end
  if before ~= math.huge then
    digCost = math.max(digCost, before - fuel())
    learned = true
  end
  return true
end

-- One step in direction d, digging first if the way is shut. force is the way home: it spends what it must. Returns true, or false and why.
local function step(d, force)
  if d < 4 then turnTo(d) end
  local shut = detect(d)
  local cost = 1 + (shut and dc() or 0)
  local last = trail[#trail]
  local after = (last ~= nil and last == opposite(d)) and #trail - 1 or #trail + 1
  if not force and fuel() < cost + after then return false, "fuel" end
  if shut then
    local ok, why = clear(d)
    if not ok then return false, why end
  end
  local moved = walk(d)
  for _ = 1, 3 do
    if moved then break end
    -- something in the way that is not rock (a drone, a dropped item): give it a moment, and dig again in case the cell shut
    if sleep then sleep(0.4) end
    if detect(d) then
      local ok, why = clear(d)
      if not ok then return false, why end
    end
    moved = walk(d)
  end
  if not moved then return false, fuel() < 1 and "fuel" or "blocked" end
  walked = walked + 1
  local m = MOVE[d]
  pos = { pos[1] + m[1], pos[2] + m[2], pos[3] + m[3] }
  if last ~= nil and last == opposite(d) then
    trail[#trail] = nil
  else
    trail[#trail + 1] = d
  end
  return true
end

local function goHome()
  while #trail > 0 do
    local ok = step(opposite(trail[#trail]), true)
    if not ok then return false end
  end
  turnTo(0)
  return true
end

-- The compass way the turtle faced when it began: nil until known.
local origin = given
-- The game knows it, when the prospector says so (and it is not a vessel turned off a compass way): that word wins over one typed, and the turtle
-- needs no step to find out. Without it, the typed word, or the step, as before.
do
  local ok, facing = pcall(function() return prospector.getFacing and prospector.getFacing() or nil end)
  if ok and COMPASS[facing] then
    if given and given ~= COMPASS[facing] then
      print("It faces " .. facing .. ", not as told: going by the game.")
    end
    origin = COMPASS[facing]
  end
end
local tallies, order = {}, {}
local mined, why = 0, nil
local skipped = {}
-- how many times in a row the ore was not where the count said it would be
local misses = 0

-- A mark's world offset (x east, z south) in the turtle's own axes, once the compass is known: along the way it first faced, and to its right.
local function toFrame(x, z)
  local ahead, right = WORLD[origin], WORLD[(origin + 1) % 4]
  return x * ahead[1] + z * ahead[2], x * right[1] + z * right[2]
end

local function scan()
  local cost = prospector.getScanFuel()
  if fuel() < cost + #trail then return nil, "fuel" end
  local ok, found = pcall(prospector.scan)
  if not ok then
    return nil, tostring(found):find("Out of fuel", 1, true) and "fuel" or ("scan: " .. unwrap(found))
  end
  return found
end

-- Which compass way a step took, from two scans either side of it: the nearest of each ore that is the same block in both moved by the step, the other way.
local function compassOf(before, after)
  local votes = { [0] = 0, 0, 0, 0 }
  for _, a in ipairs(before) do
    for _, b in ipairs(after) do
      if a.block == b.block and a.y == b.y then
        for c = 0, 3 do
          if a.x - WORLD[c][1] == b.x and a.z - WORLD[c][2] == b.z then votes[c] = votes[c] + 1 end
        end
      end
    end
  end
  local best, tied = nil, false
  for c = 0, 3 do
    if votes[c] > 0 then
      if best == nil or votes[c] > votes[best] then
        best, tied = c, false
      elseif votes[c] == votes[best] then
        tied = true
      end
    end
  end
  if tied then return nil end
  return best
end

local function wanted(found)
  local list = {}
  for _, mark in ipairs(found) do
    local name = (mark.block:gsub("^[^:]*:", ""))
    if not word or name:find(word, 1, true) then list[#list + 1] = mark end
  end
  return list
end

while mined < count do
  if turtle.getItemCount(16) > 0 then why = "full"; break end
  local found, err = scan()
  if not found then
    if err == "fuel" then why = "fuel" else printError("mine: " .. err); why = "scan" end
    break
  end
  if #wanted(found) == 0 then why = "none"; break end

  if not origin then
    -- the first scan told us something is there; one step and a second scan tell which way the turtle faces
    -- (not into an ore it can see: that step would dig the very thing it came for, and the two scans could not tell the step from the dig)
    local heading
    for h = 0, 3 do
      turnTo(h)
      local has, info = turtle.inspect()
      local ore = false
      if has and type(info) == "table" then
        for _, mark in ipairs(found) do
          if mark.block == info.name then ore = true end
        end
      end
      if not ore then
        local ok, reason = step(h)
        if ok then heading = h; break end
        if reason ~= "blocked" then why = reason; break end
      end
    end
    if why then break end
    if not heading then why = "blocked"; break end
    local after, scanErr = scan()
    if not after then
      if scanErr == "fuel" then why = "fuel" else printError("mine: " .. scanErr); why = "scan" end
      break
    end
    local compass = compassOf(found, after)
    if not compass then why = "lost"; break end
    origin = (compass - heading) % 4
    found = after
  end

  -- the nearest by steps, from here, that it can pay for and has not failed on
  local target
  -- What it takes to go there and come back, counted kindly: a dig is taken to burn what it has shown, or 1 before it has shown anything
  -- (this only decides whether to set out: every step keeps back what the way home costs, so a dearer dig turns it round, never strands it).
  local perStep = 1 + (learned and digCost or 1)
  for _, mark in ipairs(wanted(found)) do
    local a, b = toFrame(mark.x, mark.z)
    local cell = { pos[1] + a, pos[2] + b, pos[3] + mark.y }
    local key = cell[1] .. "," .. cell[2] .. "," .. cell[3]
    local steps = math.abs(a) + math.abs(b) + math.abs(mark.y)
    local need = (steps - 1) * perStep + #trail + (steps - 1) + dc() + 1
    if not skipped[key] and steps >= 1 and (not target or steps < target.steps) and fuel() >= need then
      target = { cell = cell, key = key, steps = steps, block = mark.block }
    end
  end
  if not target then
    -- nothing it can still pay for: all of it failed, or all of it is too far for the fuel left
    local any = false
    for _, mark in ipairs(wanted(found)) do
      local a, b = toFrame(mark.x, mark.z)
      if not skipped[(pos[1] + a) .. "," .. (pos[2] + b) .. "," .. (pos[3] + mark.y)] then any = true end
    end
    why = any and "fuel" or "blocked"
    break
  end

  -- walk to the cell beside it
  while true do
    local da, db, du = target.cell[1] - pos[1], target.cell[2] - pos[2], target.cell[3] - pos[3]
    if math.abs(da) + math.abs(db) + math.abs(du) <= 1 then break end
    local d
    if da ~= 0 then d = da > 0 and 0 or 2 elseif db ~= 0 then d = db > 0 and 1 or 3 else d = du > 0 and 4 or 5 end
    local ok, reason = step(d)
    if not ok then why = reason; break end
  end
  if why then break end

  -- and dig it from there
  local da, db, du = target.cell[1] - pos[1], target.cell[2] - pos[2], target.cell[3] - pos[3]
  local d
  if da ~= 0 then d = da > 0 and 0 or 2 elseif db ~= 0 then d = db > 0 and 1 or 3 else d = du > 0 and 4 or 5 end
  if d < 4 then turnTo(d) end
  -- It looks first: the ore must be what is there. If it is not, the count is wrong, which means the way it was told it faces is, so it does not dig.
  local has, info = inspect(d)
  local there = has and type(info) == "table" and info.name == target.block
  local ok, reason
  if there then
    -- the dig burns fuel too, and what is left after it must still bring the turtle home
    if fuel() < dc() + #trail then why = "fuel"; break end
    ok, reason = clear(d)
  end
  if not there then
    skipped[target.key] = true
    misses = misses + 1
    if misses >= 2 then why = "lost"; break end
  elseif ok then
    misses = 0
    mined = mined + 1
    local name = (target.block:gsub("^[^:]*:", ""))
    if not tallies[name] then order[#order + 1] = name; tallies[name] = 0 end
    tallies[name] = tallies[name] + 1
  elseif reason == "tool" then
    why = "tool"
    break
  elseif reason == "fuel" then
    why = "fuel"
    break
  else
    -- already gone, or too hard for the tool: leave it, and look for the next
    skipped[target.key] = true
  end
end

local reasons = {
  none = "nothing more of it is in reach",
  fuel = "fuel for the way home was all that was left",
  full = "its last slot is taken",
  blocked = "something it cannot break is in the way",
  tool = "it has nothing to dig with",
  lost = "the ore was not where it should be: it could not tell which way it faces, or was told wrongly (say north, east, south or west)",
  scan = "its prospector would not scan",
}

local what = ""
if mined > 0 then
  local parts = {}
  for _, name in ipairs(order) do parts[#parts + 1] = tallies[name] .. " " .. name end
  what = " (" .. table.concat(parts, ", ") .. ")"
end
if why == "none" and mined == 0 then
  print("Nothing" .. (word and (' with "' .. word .. '" in its name') or "") .. " in reach of the prospector.")
elseif why and mined == 0 and walked == 0 then
  -- it never left: nothing to turn round from
  reasons.fuel = "there is not fuel enough to go and come back"
  print(("Did not set out: %s."):format(reasons[why] or why))
elseif why then
  print(("Dug %s%s and turned for home: %s."):format(plural(mined, "block"), what, reasons[why] or why))
else
  print(("Dug %s%s, as many as asked."):format(plural(mined, "block"), what))
end

if walked == 0 and mined == 0 then return end
if not goHome() then
  printError(("mine: stopped %s from the start, at %d ahead, %d right, %d up"):format(plural(#trail, "step"), pos[1], pos[2], pos[3]))
  return
end
local left = fuel()
if left == math.huge then
  print("Back where it started.")
else
  print(("Back where it started, with %s of fuel left."):format(left))
end
