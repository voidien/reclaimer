-- furnaces
--
-- Saved with the log called "The Furnaces". A stoker's hand, from the last winter of a town whose furnaces nobody could remember lighting.
--
-- Nobody knew who had lit them, so nobody thought to ask who would put them out. They ran because the next town's
-- ran. I kept the book of which were burning, because a book is something you can hand to the next stoker. This keeps
-- the same book for your machines: every Cloud Siphon, Electrolyzer and Spinner it finds, whether its shaft is turning,
-- and how far along it is. It writes them on a Holo Projector, and says so on the computer once when one stops, starts
-- again, joins the network or goes. It lights nothing. That was never in the book.
--
-- You need: a computer, and a Holo Projector beside it or joined to it by a wired modem. A machine counts when it is
-- beside the computer or on the same network. One that you add later is picked up on the next look.
--
-- Use:   furnaces           write the board every 5 seconds
--        furnaces 30        every 30 seconds
--
-- When I could no longer say who was feeding them, I wrote in the book that they were all still burning. It was
-- true for another winter.

local every = tonumber((...)) or 5
if every < 1 then every = 1 end

local board = peripheral.find("void_reclaimer:holo_projector")
if not board then
  printError("furnaces: no Holo Projector on this network")
  return
end

-- What it keeps the book of, in the order they go on the board.
local KINDS = {
  { type = "void_reclaimer:cloud_siphon", word = "Siphon" },
  { type = "void_reclaimer:electrolyzer", word = "Electrolyzer" },
  { type = "void_reclaimer:spinner", word = "Spinner" },
}

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

-- A machine keeps the number it was first given, so "Siphon 2" is the same one when "Siphon 1" is gone.
local labels, given = {}, {}

local function labelOf(kind, device)
  local name = peripheral.getName(device)
  if not labels[name] then
    given[kind.word] = (given[kind.word] or 0) + 1
    labels[name] = kind.word .. " " .. given[kind.word]
  end
  return name, labels[name]
end

-- One machine's readings, or nothing if it went while they were being read. A shaft can turn the other way, so any speed is turning.
local function read(kind, device)
  local ok, row = pcall(function()
    local speed = device.getSpeed()
    local row = { turning = math.abs(speed) > 0, speed = speed }
    if kind.word == "Siphon" then
      row.density = device.getDensity()
      row.waiting = 0
      for _, item in pairs(device.getItems()) do
        row.waiting = row.waiting + item.count
      end
    else
      row.progress = device.getProgress()
    end
    return row
  end)
  -- a machine that went away is left out, but Ctrl+T reaches a call as an error too, and it still ends the program
  if not ok and tostring(row):find("Terminated", 1, true) then error("Terminated", 0) end
  if ok then return row end
end

local function describe(row)
  if not row.turning then return "still" end
  local rpm = ("%.0f rpm"):format(math.abs(row.speed))
  if row.density then
    return ("%s, density %.2f, %d waiting"):format(rpm, row.density, row.waiting)
  end
  return ("%.0f%%, %s"):format(row.progress * 100, rpm)
end

-- Every machine on the network, kind by kind, with what it reads.
local function look()
  local found = {}
  for _, kind in ipairs(KINDS) do
    for _, device in ipairs({ peripheral.find(kind.type) }) do
      local name, label = labelOf(kind, device)
      local row = read(kind, device)
      if row then found[#found + 1] = { name = name, label = label, row = row } end
    end
  end
  return found
end

local function count(found)
  local turning = 0
  for _, machine in ipairs(found) do
    if machine.row.turning then turning = turning + 1 end
  end
  return turning
end

local before = look()
if #before == 0 then
  printError("furnaces: no Cloud Siphon, Electrolyzer or Spinner on this network")
  return
end

print(("The Furnaces: %s, %d turning. Writing the board every %s. Hold Ctrl+T to stop."):format(
  plural(#before, "machine"), count(before), plural(every, "second")))

local last
while true do
  local now = look()
  local byName, wasByName = {}, {}
  for _, machine in ipairs(now) do byName[machine.name] = machine end
  for _, machine in ipairs(before) do wasByName[machine.name] = machine end

  for _, machine in ipairs(now) do
    local was = wasByName[machine.name]
    if not was then
      print(("%s is on the network, %s."):format(machine.label, machine.row.turning and "turning" or "still"))
    elseif was.row.turning and not machine.row.turning then
      print(("%s has stopped."):format(machine.label))
    elseif machine.row.turning and not was.row.turning then
      print(("%s is turning again."):format(machine.label))
    end
  end
  for _, was in ipairs(before) do
    if not byName[was.name] then print(("%s is gone."):format(was.label)) end
  end
  before = now

  local lines = { "THE FURNACES" }
  if #now == 0 then
    lines[2] = "Nothing here to count."
  else
    lines[2] = ("%d of %d turning"):format(count(now), #now)
    for _, machine in ipairs(now) do
      lines[#lines + 1] = machine.label .. "  " .. describe(machine.row)
    end
  end
  local text = table.concat(lines, "\n")
  if text ~= last then
    board.setLines(lines)
    last = text
  end
  sleep(every)
end
