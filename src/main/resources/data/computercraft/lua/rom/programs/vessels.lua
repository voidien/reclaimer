-- vessels: lists the vessels in reach of a Vessel Sensor, nearest first, with how fast each one moves.
-- Void Reclaimer. Run it beside a Vessel Sensor, or joined to one by a wired modem. A sensor aboard a vessel leaves its own vessel out.
-- Offsets are blocks east (x), up (y) and south (z) from the sensor.

local sensor = peripheral.find("void_reclaimer:vessel_sensor")
if not sensor then
  printError("No Vessel Sensor found. Put this computer beside one, or join them with a wired modem.")
  return
end

-- A scan can be refused (a sensor out of power): say why, without the place the error came from.
local ok, contacts = pcall(sensor.scan)
if not ok then
  printError("vessels: " .. (tostring(contacts):gsub("^[^:]*:%d+: ", "")))
  return
end
print(string.format("%d vessels in reach (%d blocks), nearest first", #contacts, sensor.getRange()))
if #contacts > 0 then
  local lines = {}
  for _, contact in ipairs(contacts) do
    local name = contact.name
    if not name or name == "" then
      name = contact.id
    end
    local line = string.format("%s: %.0f away at %+.0f %+.0f %+.0f, %.1f a second, mass %.0f",
      name, contact.distance, contact.x, contact.y, contact.z, contact.speed, contact.mass)
    -- A station tells what is docked at its clamps.
    if contact.docked then
      local docked = {}
      for _, dockedName in ipairs(contact.dockedNames) do
        docked[#docked + 1] = dockedName ~= "" and dockedName or "unnamed"
      end
      line = line .. ", docked: " .. table.concat(docked, ", ")
    end
    lines[#lines + 1] = line
  end
  textutils.pagedPrint(table.concat(lines, "\n"))
end
