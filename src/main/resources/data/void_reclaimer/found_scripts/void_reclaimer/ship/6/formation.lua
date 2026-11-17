-- formation
--
-- Saved with the log called "Last Burn", beside last-burn: the same hand, a small ship's pilot.
--
-- We left in a line, nine ships, because a line is easier to believe in. The lead knew the way and the rest of us only had to
-- stay close enough to see its lights. I could do that in my sleep, and near the end, I did. When the lead's lights went out
-- we did not break the line at once. We looked for the next light. This is that habit: it keeps the pace of the nearest ship it
-- can find, and when that ship goes out of reach or out of the world, it looks for another. It does not hold a place beside the
-- lead, only the lead's speed, so the gap you left when you started is the gap that stays. Close it up yourself first.
--
-- You need: a computer on the vessel, beside its Helm or joined to it by a wired modem, with no pilot in the chair, and
-- another vessel within the Helm's match range (128 blocks between the hulls, unless the config says otherwise).
--
-- Use:   formation          keep pace with the nearest vessel, looking again every 2 seconds
--        formation 5        look every 5 seconds
--
-- While a pilot sits at the Helm, or a clamp holds the ship, the Helm is theirs, and this waits until it is free again before it
-- asks for a match. Hold Ctrl+T and it lets go of the Helm: the vessel is then empty, or parked if the Helm's parking switch is on.

local every = tonumber((...)) or 2
if every < 1 then every = 1 end

local helm = peripheral.find("void_reclaimer:helm")
if not helm then
  printError("formation: no Helm found. Put this computer beside one, or on its wired network.")
  return
end
if not helm.isOnShip() then
  printError("formation: this Helm is not built into a ship, so there is nothing to fly in line.")
  return
end

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

local function called(name)
  if name == nil or name == "" then return "a vessel with no name" end
  return name
end

print(("Keeping pace with the nearest vessel, looking every %s. Hold Ctrl+T to stop."):format(plural(every, "second")))

-- What the line is now, said once each time it changes: "pilot", "docked", "searching", or the name of the vessel it keeps pace with.
local state, lead = nil, nil

local function look()
  if helm.getPilot() then return "pilot" end
  if helm.isDocked() then return "docked" end
  local command = helm.getAutopilot()
  if not (command and command.command == "matchVelocity" and command.vessel ~= nil) then
    -- No match: ask for one. It is refused when no vessel is in range, and it ends by itself when its vessel is out of range or gone.
    if not helm.matchVelocity() then return "searching" end
    command = helm.getAutopilot()
    if not (command and command.command == "matchVelocity" and command.vessel ~= nil) then return "searching" end
  end
  return "following", command.vessel
end

local function say(now, vessel)
  if now == state and (now ~= "following" or vessel == lead) then return end
  if now == "pilot" then
    print("A pilot sits at the Helm: waiting for the chair to be empty.")
  elseif now == "docked" then
    print("The ship is docked: waiting for the clamp to let go.")
  elseif now == "searching" then
    if state == "following" then
      print(("Lost %s: it is out of range or gone. Looking for another."):format(called(lead)))
    else
      print("No other vessel in range: looking.")
    end
  else
    print(("Keeping pace with %s."):format(called(vessel)))
  end
  state, lead = now, vessel
end

local ok, err = pcall(function()
  while true do
    say(look())
    sleep(every)
  end
end)

-- Ctrl+T (or anything else that stops it): let go of the Helm, then stop the same way.
pcall(helm.clearAutopilot)
pcall(helm.clearInput)
error(err, 0)
