-- rota
--
-- Saved with the log called "Manifest", beside manifest: the same ferry, and the mate who kept the duty roster.
--
-- The purser kept the count. Someone has to say who carries what, and the count never told anyone where to be. So I kept a
-- roster, in a file, because a file does not forget when the ship does. Each line is one job that must always have a hand on
-- it. When a drone is idle and charged, it gets the first job nobody holds. When a drone is lost, or taken off, its job is
-- nobody's again, and the next idle drone gets it. I never gave an order twice. I only made sure each line had someone.
--
-- You need: a computer beside a Charging Pad, or joined to one by a wired modem, and a file of jobs. Only the drones of the
-- pad's owner take orders from it, and a drone that is carrying something finishes first.
--
-- Use:   rota                  read rota.txt, and look every 10 seconds
--        rota plan.txt 30      read plan.txt, and look every 30 seconds
--
-- The file has one job to a line. Whole numbers are blocks. A # begins a note, and the word "to" is only for the reader:
--
--     ferry 10 64 20  to  12 64 25       carry from the inventory at the first place to the one at the second
--     mine  40 70 33  to  12 64 25       dig the asteroid rock at the first place, and bring it to the inventory at the second
--     collect 100 80 100                 gather cloud dust at that place, and bring it to the one who owns the drone
--
-- The file is read again every time it looks, so a line you add is staffed at the next look. A line you take away is not
-- recalled: a drone keeps the job it has until you clear it with the pad.

local file = ... or "rota.txt"
local every = tonumber((select(2, ...))) or 10
if every < 1 then every = 1 end

local MIN = 0.5

local pads = { peripheral.find("void_reclaimer:charging_pad") }
if #pads == 0 then
  printError("rota: no Charging Pad on this network")
  return
end

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

local function short(drone)
  return tostring(drone.id):sub(1, 8)
end

local WORDS = { ferry = 6, mine = 6, collect = 3 }

-- The file's jobs, and what is wrong with the lines that are not jobs. Each job is { kind, from, to, text }.
local function parse(text)
  local jobs, problems = {}, {}
  local number = 0
  for line in (text .. "\n"):gmatch("(.-)\r?\n") do
    number = number + 1
    local body = (line:gsub("#.*", "")):gsub(",", " ")
    local words = {}
    for word in body:gmatch("%S+") do
      if word ~= "to" and word ~= "->" then words[#words + 1] = word end
    end
    if #words > 0 then
      local kind = words[1]:lower()
      local numbers, bad = {}, false
      for i = 2, #words do
        local n = tonumber(words[i])
        if n == nil or n ~= math.floor(n) then bad = true end
        numbers[#numbers + 1] = n
      end
      local label = ("line %d, \"%s\""):format(number, table.concat(words, " "))
      if WORDS[kind] == nil then
        problems[#problems + 1] = label .. ": I do not know that job. I know ferry, mine and collect."
      elseif bad or #words - 1 ~= WORDS[kind] then
        problems[#problems + 1] = label .. (": a %s wants %d whole numbers."):format(kind, WORDS[kind])
      else
        local job = { kind = kind, from = { numbers[1], numbers[2], numbers[3] }, text = table.concat(words, " "), line = number }
        if kind ~= "collect" then job.to = { numbers[4], numbers[5], numbers[6] } end
        jobs[#jobs + 1] = job
      end
    end
  end
  return jobs, problems
end

local function read()
  local path = shell.resolve(file)
  if not fs.exists(path) then return nil end
  local handle = fs.open(path, "r")
  if not handle then return nil end
  local text = handle.readAll()
  handle.close()
  return text
end

local function same(link, place)
  return link ~= nil and link.x == place[1] and link.y == place[2] and link.z == place[3]
end

-- Whether this drone holds this job: the job's kind and every place of it.
local function holds(drone, job)
  if drone.job ~= job.kind then return false end
  if job.kind == "ferry" then
    return same(drone.source, job.from) and same(drone.destination, job.to)
  elseif job.kind == "mine" then
    return same(drone.mine, job.from) and same(drone.destination, job.to)
  end
  return same(drone.collect, job.from)
end

local function say(drone, job)
  if job.kind == "ferry" then
    return ("%s: ferry %d %d %d to %d %d %d."):format(short(drone), job.from[1], job.from[2], job.from[3], job.to[1], job.to[2], job.to[3])
  elseif job.kind == "mine" then
    return ("%s: mine %d %d %d to %d %d %d."):format(short(drone), job.from[1], job.from[2], job.from[3], job.to[1], job.to[2], job.to[3])
  end
  return ("%s: collect at %d %d %d."):format(short(drone), job.from[1], job.from[2], job.from[3])
end

-- Every drone in reach of any pad, each once, and the pad to give it orders by: the first pad whose owner it is, else the first.
local function muster()
  local list, byId, via = {}, {}, {}
  for _, pad in ipairs(pads) do
    for _, drone in ipairs(pad.getDrones()) do
      local seen = byId[drone.id]
      if not seen then
        via[drone.id] = pad
        byId[drone.id] = drone
        list[#list + 1] = drone
      elseif not seen.yours and drone.yours then
        via[drone.id] = pad
        for i, was in ipairs(list) do
          if was == seen then list[i] = drone end
        end
        byId[drone.id] = drone
      end
    end
  end
  return list, via
end

local function give(pad, drone, job)
  if job.kind == "ferry" then
    return pcall(pad.setFerry, drone.id, job.from[1], job.from[2], job.from[3], job.to[1], job.to[2], job.to[3])
  elseif job.kind == "mine" then
    return pcall(pad.setMine, drone.id, job.from[1], job.from[2], job.from[3], job.to[1], job.to[2], job.to[3])
  end
  return pcall(pad.setCollect, drone.id, job.from[1], job.from[2], job.from[3])
end

local told, waiting = {}, nil

local function tellOnce(text)
  if not told[text] then
    told[text] = true
    printError("rota: " .. text)
  end
end

-- One look: read the file, and give each job nobody holds to an idle drone.
local function look(first)
  local text = read()
  if text == nil then
    tellOnce(("no file called %s any more, so the jobs stay as they were."):format(file))
    return
  end
  local jobs, problems = parse(text)
  for _, problem in ipairs(problems) do tellOnce(file .. " " .. problem) end
  local drones, via = muster()
  if first then
    print(("Rota: %s in %s, %s in reach."):format(plural(#jobs, "job"), file, plural(#drones, "drone")))
    print("Watching. Hold Ctrl+T to stop.")
  end

  -- A drone holds one job only: the first job it is doing, line by line.
  local held = {}
  local open = {}
  for _, job in ipairs(jobs) do
    local found = false
    for _, drone in ipairs(drones) do
      if not held[drone.id] and holds(drone, job) then
        held[drone.id] = true
        found = true
        break
      end
    end
    if not found then open[#open + 1] = job end
  end

  local idle = {}
  for _, drone in ipairs(drones) do
    if drone.job == "none" and drone.yours and not drone.carrying and drone.battery >= MIN then
      idle[#idle + 1] = drone
    end
  end

  local left = 0
  for _, job in ipairs(open) do
    if #idle == 0 then
      left = left + 1
    else
      local ok, why = give(via[idle[1].id], idle[1], job)
      if ok then
        print(say(idle[1], job))
        table.remove(idle, 1)
      else
        tellOnce(("%s line %d, \"%s\": %s"):format(file, job.line, job.text, tostring(why)))
      end
    end
  end
  if left ~= waiting then
    local was = waiting
    waiting = left
    if left == 1 then
      print("1 job waits for a drone.")
    elseif left > 1 then
      print(left .. " jobs wait for a drone.")
    elseif was then
      print("Every job has a drone.")
    end
  end
end

if read() == nil then
  printError(("rota: no plan in %s. Write one job to a line, such as: ferry 10 64 20 to 12 64 25"):format(file))
  return
end

look(true)
while true do
  sleep(every)
  look(false)
end
