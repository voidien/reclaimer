-- square
--
-- Saved with the log called "The Lots". A clerk's hand, in the last years of a town that was on the ships' list.
--
-- There were places for one in forty. We drew lots in the square, and the whole town stood and watched, because it was
-- the only fair way anyone could think of, and fair is what you hold on to when nothing else is left. I kept the idea.
-- This puts the numbers that matter where everyone can read them: what the stores hold, what the drones are doing and
-- what the sky is about to do. It writes them on a Holo Projector, and writes again only when a number has changed.
--
-- You need: a computer, and a Holo Projector beside it or joined to it by a wired modem. What else it finds on the
-- network goes on the board, and what it does not find is left off: any energy store (a battery, a Heater, a Relay), a
-- Charging Pad (its drones), a Sky Sensor (the weather).
--
-- Use:   square             write the board every 5 seconds
--        square 30          every 30 seconds
--
-- Nobody could ever say we hid the count. We only hid what it meant.

local every = tonumber((...)) or 5
if every < 1 then every = 1 end

local board = peripheral.find("void_reclaimer:holo_projector")
if not board then
  printError("square: no Holo Projector on this network")
  return
end

local pads = { peripheral.find("void_reclaimer:charging_pad") }
local sky = peripheral.find("void_reclaimer:sky_sensor")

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
  if seconds < 60 then return plural(math.floor(seconds), "second") end
  return plural(math.floor(seconds / 60), "minute")
end

local function lines()
  local list = { "THE SQUARE" }

  local stored, capacity, stores = 0, 0, 0
  for _, store in ipairs({ peripheral.find("energy_storage") }) do
    stored = stored + store.getEnergy()
    capacity = capacity + store.getEnergyCapacity()
    stores = stores + 1
  end
  if stores > 0 then
    list[#list + 1] = ("Power  %s of %s FE"):format(group(stored), group(capacity))
  end

  if #pads > 0 then
    local seen, drones, working = {}, 0, 0
    for _, pad in ipairs(pads) do
      for _, drone in ipairs(pad.getDrones()) do
        if not seen[drone.id] then
          seen[drone.id] = true
          drones = drones + 1
          if drone.status == "working" then working = working + 1 end
        end
      end
    end
    list[#list + 1] = ("Drones %s in reach, %d working"):format(drones, working)
  end

  if sky then
    local now = sky.getWeather()
    if now.state == "calm" then
      list[#list + 1] = "Sky    calm"
    else
      local name = tostring(now.id):match(":(.+)$") or tostring(now.id)
      list[#list + 1] = ("Sky    %s %s, %s left"):format((name:gsub("_", " ")), now.state, howLong(now.secondsLeft))
    end
  end

  if #list == 1 then list[2] = "Nothing here to count." end
  return list
end

print(("Writing the board every %s. Hold Ctrl+T to stop."):format(plural(every, "second")))
local last
while true do
  local now = lines()
  local text = table.concat(now, "\n")
  if text ~= last then
    board.setLines(now)
    last = text
  end
  sleep(every)
end
