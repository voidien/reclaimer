-- the-count
--
-- Saved with the log called "The Count". A clerk on a farming ship wrote it, the one who was told to stop writing the
-- numbers down.
--
-- The wheat came in short three years running, and nobody could say why, because nobody had kept the numbers. I kept
-- them anyway. This is what I kept, for a Cloud Siphon: every turn it takes what the siphon has made, puts it in the
-- chest under the turtle, and writes down how many came in, how thick the cloud was and whether the shaft was turning.
-- When a turn comes in short, it says what the readings say about why. It mends nothing. A clerk only counts, and the
-- count is worth having when the answer is not the one anyone wanted.
--
-- You need: a turtle with an empty bag, facing a Cloud Siphon, with a chest (or any inventory) under it. The siphon wants
-- a turning shaft and a dense cloud to sit in. With no chest the bag fills, and it says so and stops.
--
-- Use:   the-count          count every 60 seconds
--        the-count 30       count every 30 seconds
--
-- Each count goes on the screen and on /count.log, a line a count, with the day. A turn is short when it brings in under
-- three fifths of what the good turns averaged; the first turn is a good one, if anything comes in, for it is all there
-- is to go by.

local every = math.floor(tonumber((...)) or 60)
if every < 1 then every = 1 end

local LEDGER = "/count.log"
local SHORT = 0.6
local CHANGED = 0.8

if not turtle then
  printError("the-count: this is not a turtle")
  return
end

local siphon = peripheral.find("void_reclaimer:cloud_siphon")
if not siphon then
  printError("the-count: no Cloud Siphon beside this turtle")
  return
end

-- What the turtle holds: each item's id to how many, and the total. getItemDetail costs the turtle a tick a call and
-- getItemCount nothing, so only a slot with something in it is asked what it is.
local function bag()
  local items, total = {}, 0
  for slot = 1, 16 do
    if turtle.getItemCount(slot) > 0 then
      local stack = turtle.getItemDetail(slot)
      if stack then
        items[stack.name] = (items[stack.name] or 0) + stack.count
        total = total + stack.count
      end
    end
  end
  return items, total
end

local _, held = bag()
if held > 0 then
  printError("the-count: empty the turtle's bag first, for it puts everything it holds in the chest")
  return
end

-- "metallic_grains 14, silicon_grit 3": the ids without their mod, in order, so two counts read alike.
local function describe(items)
  local names = {}
  for name in pairs(items) do names[#names + 1] = name end
  table.sort(names)
  local parts = {}
  for _, name in ipairs(names) do
    parts[#parts + 1] = name:gsub("^[^:]*:", "") .. " " .. items[name]
  end
  return table.concat(parts, ", ")
end

local function write(line)
  local file = fs.open(LEDGER, "a")
  if file then
    file.writeLine(("Day %d. %s"):format(os.day(), line))
    file.close()
  end
end

-- Takes what the siphon has made and puts it in the chest below. Gives what came in (id to how many, and in all), what is
-- still in the bag because nothing would take it, and whether the siphon had anything for the turtle to take.
local function turn()
  local before, was = bag()
  local waiting = next(siphon.getItems()) ~= nil
  while turtle.suck() do end
  local after, now = bag()
  local came = {}
  for name, count in pairs(after) do
    local more = count - (before[name] or 0)
    if more > 0 then came[name] = more end
  end
  for slot = 1, 16 do
    if turtle.getItemCount(slot) > 0 then
      turtle.select(slot)
      turtle.dropDown()
    end
  end
  turtle.select(1)
  local _, kept = bag()
  return came, now - was, kept, waiting
end

print(("The Count: every %d %s. Hold Ctrl+T to stop."):format(every, every == 1 and "second" or "seconds"))

-- What the good turns came to: how many turns, the items, and the density and shaft speed they had.
local goodTurns, goodItems, goodDensity, goodSpeed = 0, 0, 0, 0
local counts = 0

while true do
  sleep(every)
  counts = counts + 1
  local came, got, kept, waiting = turn()

  -- the siphon had something and the turtle could take none of it: that is a fault in the setting, not a short turn
  if got == 0 and waiting then
    if turtle.getItemCount(16) > 0 then
      printError("the-count: the bag is full and nothing takes from it: put a chest under the turtle")
    else
      printError("the-count: the siphon holds items the turtle cannot take: face the siphon")
    end
    return
  end

  local density = siphon.getDensity()
  local speed = math.abs(siphon.getSpeed())

  local line = ("Count %d: %d in %d s"):format(counts, got, every)
  if got > 0 then line = line .. " (" .. describe(came) .. ")" end
  line = line .. (". Density %.2f, shaft %.0f rpm."):format(density, speed)

  -- why a turn is short, from what the siphon says now against what it said on the good turns
  local function why()
    if speed <= 0 then return "the shaft is still" end
    if density <= 0 then return "the siphon is outside a cloud" end
    if goodTurns > 0 then
      local was = goodDensity / goodTurns
      if density < CHANGED * was then
        return ("the cloud is thinner than it was, %.2f against %.2f"):format(density, was)
      end
      was = goodSpeed / goodTurns
      if speed < CHANGED * was then
        return ("the shaft is slower than it was, %.0f rpm against %.0f"):format(speed, was)
      end
    end
    if got == 0 then return "the cloud is too thin here" end
    return "nothing in the siphon's readings says why"
  end

  local good = true
  if got == 0 then
    line = line .. " Nothing came in: " .. why() .. "."
    good = false
  elseif goodTurns > 0 and got < SHORT * (goodItems / goodTurns) then
    line = line .. (" Short of the %.0f it averages: %s."):format(goodItems / goodTurns, why())
    good = false
  end
  if good then
    goodTurns = goodTurns + 1
    goodItems = goodItems + got
    goodDensity = goodDensity + density
    goodSpeed = goodSpeed + speed
  end

  print(line)
  write(line)

  if kept > 0 then
    print(("%d still in the bag: the chest below is full or not there."):format(kept))
  end
  if turtle.getItemCount(16) > 0 then
    printError("the-count: the bag is full and nothing takes from it: put a chest under the turtle")
    return
  end
end
