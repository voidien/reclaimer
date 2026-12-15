-- vr: Void Reclaimer's programs under one name. "vr survey iron" runs survey with "iron", and so on; "vr" alone lists them.
-- Void Reclaimer. Each command is also a program of its own in the ROM (survey, vessels, dock, mine, status, here, goto,
-- intercept, assist), with its own help page.

local commands = {
  { name = "survey", args = "[word]", what = "ore near a scanner or prospector" },
  { name = "vessels", args = "", what = "vessels near a Vessel Sensor" },
  { name = "dock", args = "", what = "fly in to a free Docking Clamp" },
  { name = "mine", args = "[word]", what = "a turtle digs the nearest ore" },
  { name = "status", args = "", what = "the Cortex's readings of the body" },
  { name = "here", args = "", what = "where the Helm or Cortex says this computer stands" },
  { name = "goto", args = "<x> <y> <z>", what = "fly to a spot and stop" },
  { name = "intercept", args = "", what = "pace the nearest vessel" },
  { name = "assist", args = "", what = "talk with this computer's daemon" },
}

local function list()
  print("vr <command>: Void Reclaimer's programs")
  for _, command in ipairs(commands) do
    local usage = command.args ~= "" and command.name .. " " .. command.args or command.name
    print(string.format("  %-16s %s", usage, command.what))
  end
  print('"help <command>" tells more.')
end

local args = { ... }
local wanted = table.remove(args, 1)
if not wanted or wanted == "help" then
  list()
  return
end
for _, command in ipairs(commands) do
  if command.name == wanted then
    -- The ROM's own copy, so a file of the same name in the computer's folder is not run instead; execute, not run, hands each
    -- argument over as it is ("vr survey \"a b\"" gives survey one word, where run would split it in two).
    shell.execute("/rom/programs/" .. command.name .. ".lua", table.unpack(args))
    return
  end
end
printError(string.format('vr: no command "%s".', wanted))
list()
