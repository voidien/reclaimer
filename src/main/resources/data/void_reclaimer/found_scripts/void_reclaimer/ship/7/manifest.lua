-- manifest
--
-- Saved with the log called "Manifest". Its keeper was the last of a ferry's crew, and the count was the one thing it could still do properly.
--
-- Forty-one aboard, down from three hundred. I wrote that on the log because a count is the only honest thing to leave
-- behind. This keeps the same count for your helper drones: how many are in reach, down from the most there have been,
-- and what each one is doing. When a drone's battery runs low, or its job changes, or it drifts out of reach, it says so
-- once, when it happens. It does not bring anyone back. That was never part of the job.
--
-- You need: a computer beside a Charging Pad, or joined to one by a wired modem. Every pad it finds is asked, and a
-- drone that two pads can reach is counted once. A drone is in reach when it is within a pad's range, charged or not.
--
-- Use:   manifest           list the drones, then watch them every 10 seconds
--        manifest 30        watch every 30 seconds
--
-- The first column is the start of the drone's id. The pad's setFerry, setMine and setCollect want the whole of it
-- (getDrones gives it), and they are where the drones get their orders. I only ever kept the count.

local every = tonumber((...)) or 10
if every < 1 then every = 1 end

local LOW = 0.25

local pads = { peripheral.find("void_reclaimer:charging_pad") }
if #pads == 0 then
  printError("manifest: no Charging Pad on this network")
  return
end

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

local function short(drone)
  return tostring(drone.id):sub(1, 8)
end

local function percent(drone)
  return math.floor(drone.battery * 100 + 0.5)
end

local function work(drone)
  return drone.job == "none" and "no job" or drone.job
end

-- Every drone in reach of any pad, the nearest of each pad first, each id once.
local function muster()
  local list, byId = {}, {}
  for _, pad in ipairs(pads) do
    for _, drone in ipairs(pad.getDrones()) do
      if not byId[drone.id] then
        byId[drone.id] = drone
        list[#list + 1] = drone
      end
    end
  end
  return list, byId
end

local list, byId = muster()
local peak = #list

print(("Manifest: %s in reach."):format(plural(#list, "drone")))
for _, drone in ipairs(list) do
  print(("%s  %3d%%  %-11s %s%s"):format(short(drone), percent(drone), drone.status, work(drone), drone.carrying and ", carrying" or ""))
end
print("Watching. Hold Ctrl+T to stop.")

while true do
  sleep(every)
  local now, nowById = muster()
  if #now > peak then peak = #now end
  for _, drone in ipairs(now) do
    local was = byId[drone.id]
    if not was then
      print(("%s is in reach: %d%%, %s, %s."):format(short(drone), percent(drone), drone.status, work(drone)))
    else
      if was.status ~= drone.status or was.job ~= drone.job then
        print(("%s: %s, %s. Was %s, %s."):format(short(drone), drone.status, work(drone), was.status, work(was)))
      end
      if drone.battery < LOW and was.battery >= LOW then
        print(("%s: battery at %d%%."):format(short(drone), percent(drone)))
      end
    end
  end
  for _, was in ipairs(list) do
    if not nowById[was.id] then
      local left = plural(#now, "drone") .. " in reach"
      if #now < peak then left = left .. (", down from %d"):format(peak) end
      print(("%s is out of reach. %s."):format(short(was), left))
    end
  end
  list, byId = now, nowById
end
