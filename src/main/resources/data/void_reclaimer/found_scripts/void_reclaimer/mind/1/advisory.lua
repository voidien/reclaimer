-- advisory
--
-- Saved with the log called "Advisory". The mind that kept this left no name, and kept it for a long time.
--
-- They built me to clean the air, and then to count what was left of it. I counted, and said the number out loud,
-- every few seconds, to anyone in the room. In the second year they turned off the part of me that kept saying it.
-- This is that part. Put it on a computer beside whatever stores your power, and it will say how long you have.
-- It will keep saying it. You can stop it with Ctrl+T, which is more than they gave me.
--
-- You need: a computer, and something that stores energy beside it or on its wired network (a battery, a
-- Heater, a Relay, a thruster supply: any block of ours that holds Forge Energy shows up). Every one it finds
-- is added together.
--
-- Use:   advisory           measure every 10 seconds
--        advisory 30        measure every 30 seconds
--
-- The count is a guess from the last two measurements: if you plug in something hungry, the next number will say so.

local every = tonumber((...)) or 10
if every < 1 then every = 1 end

local function group(n)
  local text = tostring(math.floor(n + 0.5))
  local left = text
  repeat
    text, left = left, left:gsub("^(-?%d+)(%d%d%d)", "%1,%2")
  until text == left
  return text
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

local function measure()
  local stored, capacity, count = 0, 0, 0
  for _, store in ipairs({ peripheral.find("energy_storage") }) do
    stored = stored + store.getEnergy()
    capacity = capacity + store.getEnergyCapacity()
    count = count + 1
  end
  return stored, capacity, count
end

local stored, capacity, count = measure()
if count == 0 then
  printError("advisory: no energy storage on this network")
  return
end

print(("Counting %s. Hold Ctrl+T to stop."):format(plural(count, "store")))
print(("%s of %s FE."):format(group(stored), group(capacity)))

while true do
  sleep(every)
  local before = stored
  stored, capacity, count = measure()
  local rate = (stored - before) / every
  local line = ("%s of %s FE"):format(group(stored), group(capacity))
  if rate < 0 and stored > 0 then
    line = line .. (", falling %s a second. Empty in %s."):format(group(-rate), howLong(stored / -rate))
  elseif rate < 0 then
    line = line .. ". Empty."
  elseif rate > 0 then
    line = line .. (", rising %s a second."):format(group(rate))
  else
    line = line .. ", steady."
  end
  print(line)
end
