-- dock: flies this vessel in to the nearest free Docking Clamp with the Helm's own autopilot (approachDock), and says how it went.
-- Void Reclaimer. Run it on a computer aboard the vessel, beside the Helm or joined to it by a wired modem, with nobody at the
-- Helm and a station's clamp in range. Hold Ctrl+T to stop: the Helm then stops the drift and holds the vessel.

local helm = peripheral.find("void_reclaimer:helm")
if not helm then
  printError("No Helm found. Put this computer beside the Helm, or join them with a wired modem.")
  return
end
if not helm.isOnShip() then
  printError("This Helm is not built into a ship.")
  return
end
if helm.isDocked() then
  local station = helm.getDockedTo()
  print(station and ("Docked at " .. station .. ".") or "Docked.")
  return
end
local pilot = helm.getPilot()
if pilot then
  printError(pilot .. " sits at the Helm: a pilot flies, not this computer.")
  return
end

-- Why the clamp would not take the vessel yet, from getApproach(); nil when it would.
local function waitingFor(a)
  if not a.powered then
    return "the clamp has no redstone signal"
  elseif not a.faceClear then
    return "the cell in front of the clamp is taken"
  elseif a.yaw > a.tolerance or a.level > a.tolerance then
    return string.format("lining up (%.0f and %.0f degrees off, %.0f allowed)", a.yaw, a.level, a.tolerance)
  end
  return nil
end

local function status(a)
  if not a then
    return "No free clamp in range"
  end
  local text = string.format("%.1f blocks out, closing at %.1f a second", a.distance, a.closing)
  local why = waitingFor(a)
  if why then
    text = text .. "; " .. why
  end
  return text
end

-- How the command ended, by the reason vr_autopilot_done gives. A word not here is an end too.
local ends = {
  docked = "Docked.",
  refused = "The clamp turned the vessel away: a cell it would land in is taken.",
  not_ready = "The clamp would not take the vessel for 30 seconds",
  out_of_range = "The clamp is out of range now, gone, or took another vessel.",
  cleared = "The autopilot was cleared.",
  replaced = "Another command, or another computer, took the Helm.",
  pilot = "A pilot took the Helm.",
  script_lost = "The Helm stopped hearing from this computer.",
}

local first = helm.getApproach()
if not first then
  printError("No free Docking Clamp in range. Fly nearer a station's clamp and run dock again.")
  return
end
print("Docking" .. (first.station and (" at " .. first.station) or "") .. ". Hold Ctrl+T to stop.")
helm.listen()
if not helm.approachDock() then
  printError("The Helm did not take the command: a pilot sat down, a clamp holds the vessel, or no clamp is free.")
  return
end
-- The number this command has, so its end can be read after the fact when the event for it is lost (the loop below).
local serial = (helm.getAutopilot() or {}).serial

local _, row = term.getCursorPos()
local function show(text)
  term.setCursorPos(1, row)
  term.clearLine()
  term.write(text)
end

-- Ends that leave this computer the Helm's script, gone silent: the Helm soon treats it as lost and does what it was told to then.
local stillOurs = { terminate = true, not_ready = true, refused = true, out_of_range = true, cleared = true }

local function leave(text, reason)
  print()
  print(text)
  if not stillOurs[reason] then
    return
  elseif helm.getOnScriptLoss() == "coast" then
    print("In a few seconds the Helm lets go and the vessel coasts.")
  else
    print("In a few seconds the Helm holds the vessel still, until a pilot sits or a script flies it.")
  end
end

-- Says how the command ended and leaves. An end is told as an event and read from the Helm: the event is lost when it lands while a
-- call on the main thread waits, as the ones below do.
local last = first
local function ended(reason)
  local text = ends[reason] or ("The autopilot ended: " .. tostring(reason) .. ".")
  if reason == "not_ready" then
    local why = waitingFor(last)
    text = text .. (why and (": " .. why .. ".") or ".")
  end
  leave(text, reason)
end

local timer = os.startTimer(0)
while true do
  local event, a1, a2, a3 = os.pullEventRaw()
  if event == "terminate" then
    helm.clearAutopilot()
    leave("Stopped.", "terminate")
    return
  elseif event == "timer" and a1 == timer then
    -- Speaks for the Helm's dead man's switch without giving a new command (the approach flies the dampener itself), and only
    -- while this computer flies: setDampener would take the Helm back from a pilot or a computer that just took it.
    if helm.hasControl() then
      helm.setDampener(true)
    end
    last = helm.getApproach() or last
    -- The Helm keeps how the last command ended after it has gone: this one's end, if the event for it was lost.
    local over = helm.getLastAutopilotEnd()
    if serial and over and over.serial == serial and over.command == "approachDock" then
      ended(over.reason)
      return
    end
    show(status(last))
    timer = os.startTimer(1)
  elseif event == "vr_autopilot_done" and a2 == "approachDock" then
    ended(a3)
    return
  end
end
