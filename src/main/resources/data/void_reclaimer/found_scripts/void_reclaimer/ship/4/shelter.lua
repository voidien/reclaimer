-- shelter
--
-- Saved with the log called "The Rain". Whoever kept the doors on this ship wrote it, and left no name.
--
-- On the ground we learned to come in when the clouds turned yellow. Up here the yellow is an ion storm,
-- or a flare, or a belt of grit, and the lesson is the same, but nobody is awake at the right hour to
-- learn it. So the doors learn it. This shuts every door it can reach when weather is on its way, and
-- opens again only the doors it shut, once the sky is clear. A door that was shut before stays shut.
--
-- You need: a computer; a Sky Sensor; the doors (Hull Doors, Hull Hatches, Sliding Hatches, Iris
-- Hatches); and a wired modem on the computer and on each of those, joined by cable, each modem
-- switched on by a right-click. A door held open by redstone stays open: that is the redstone's say.
--
-- Use:   shelter                 shut for any weather
--        shelter ion_storm       shut only for the weather named (more than one name is fine)
--
-- We were good at roofs. This is a roof that closes itself.

local DOORS = {
  ["void_reclaimer:hull_door"] = true,
  ["void_reclaimer:sliding_hatch"] = true,
  ["void_reclaimer:iris_hatch"] = true,
}

local only = {}
for _, word in ipairs({ ... }) do only[word] = true end

-- "void_reclaimer:ion_storm" is told as "ion_storm" too.
local function wanted(id)
  if next(only) == nil then return true end
  return only[id] or only[tostring(id):match(":(.+)$") or id] or false
end

local sky = peripheral.find("void_reclaimer:sky_sensor")
if not sky then
  printError("shelter: no Sky Sensor on this network")
  return
end

local function doors()
  local found = {}
  for _, name in ipairs(peripheral.getNames()) do
    if DOORS[peripheral.getType(name)] then found[#found + 1] = peripheral.wrap(name) end
  end
  return found
end

-- The doors this program shut. Only these are opened again.
local shut = {}

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

local function shelter()
  for _, door in ipairs(doors()) do
    local ok, closed = pcall(function() return door.isOpen() and door.close() end)
    if ok and closed then shut[#shut + 1] = door end
  end
  print(("Sheltering: %s shut"):format(plural(#shut, "door")))
end

local function reopen()
  local opened = 0
  for _, door in ipairs(shut) do
    local ok, did = pcall(door.open)
    if ok and did then opened = opened + 1 end
  end
  shut = {}
  print(("Clear: %s open"):format(plural(opened, "door")))
end

local function watch()
  local now = sky.getWeather()
  if now.state ~= "calm" and wanted(now.id) then shelter() end
  while true do
    local event, _, id = os.pullEvent()
    if event == "vr_weather_warning" and wanted(id) then
      shelter()
    elseif event == "vr_weather_ended" and wanted(id) then
      reopen()
    end
  end
end

sky.listen()
print("Watching the sky. Hold Ctrl+T to stop.")
local ok, err = pcall(watch)
sky.stopListening()
if not ok and err ~= "Terminated" then error(err, 0) end
