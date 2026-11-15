-- survey: lists the ore and rich rock in reach of a Survey Scanner (or of an Ore Prospector on a turtle), nearest first.
-- Void Reclaimer. Run it beside a Survey Scanner, joined to one by a wired modem, or on a turtle that carries an Ore Prospector.
-- Offsets are blocks east (x), up (y) and south (z) from the scanner or the turtle. "survey iron" lists only blocks with "iron" in their name.

local filter = ...
local scanner = peripheral.find("void_reclaimer:survey_scanner") or peripheral.find("void_reclaimer:ore_prospector")
if not scanner then
  printError("No Survey Scanner or Ore Prospector found. Put this computer beside a scanner, join them with a wired modem, or use a turtle with the Ore Prospector.")
  return
end

-- A scan can be refused (a turtle's prospector out of fuel): say why, without the place the error came from.
local ok, found = pcall(scanner.scan)
if not ok then
  printError("survey: " .. (tostring(found):gsub("^[^:]*:%d+: ", "")))
  return
end
local lines = {}
for _, mark in ipairs(found) do
  local name = (mark.block:gsub("^[^:]*:", ""))
  if not filter or name:find(filter, 1, true) then
    lines[#lines + 1] = string.format("%-26s %+5d %+5d %+5d %7.1f", name, mark.x, mark.y, mark.z, mark.distance)
  end
end

print(string.format("%d of %d blocks in reach (%d blocks), nearest first", #lines, #found, scanner.getRange()))
if #lines > 0 then
  print(string.format("%-26s %5s %5s %5s %7s", "block", "x", "y", "z", "away"))
  textutils.pagedPrint(table.concat(lines, "\n"))
end
