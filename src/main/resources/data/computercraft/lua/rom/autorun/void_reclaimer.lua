-- Void Reclaimer: Tab completion for its programs in the ROM. CC runs every file in /rom/autorun once as a computer starts, after its own
-- completions are set, so "vr s" and "mine iron 20 n" finish with Tab. Nothing here runs a program.

-- The commands "vr" runs, as /rom/programs/vr.lua lists them (a test keeps the two the same).
local commands = { "survey", "vessels", "dock", "mine", "status", "here", "goto", "intercept", "help" }
local directions = { "north", "east", "south", "west" }

-- What is left to type of each word that starts with text, as CC's completions are: "s" gives "urvey " and "tatus ". A word typed whole
-- gives a space, to move on to the next one.
local function choices(text, words)
  local found = {}
  for _, word in ipairs(words) do
    if #word + 1 > #text and word:sub(1, #text) == text then
      found[#found + 1] = word:sub(#text + 1) .. " "
    end
  end
  return found
end

-- "vr" completes its command, and what comes after "vr mine" is mine's.
shell.setCompletionFunction("rom/programs/vr.lua", function(_, index, text, previous)
  if index == 1 then
    return choices(text, commands)
  elseif previous[2] == "mine" then
    return choices(text, directions)
  end
end)

-- "mine [word] [count] [north|east|south|west]": the way the turtle faces can be any word after the first.
shell.setCompletionFunction("rom/programs/mine.lua", function(_, _, text)
  return choices(text, directions)
end)
