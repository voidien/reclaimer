-- goto: flies this vessel to a spot in the world with the Helm's own autopilot (holdPosition), and says when it is there.
-- Void Reclaimer. Run it on a computer aboard the vessel, beside the Helm or joined to it by a wired modem, with nobody at the
-- Helm. "goto <x> <y> <z>", or "vr goto <x> <y> <z>". Hold Ctrl+T to stop: the Helm then holds the vessel where it is.

local args = { ... }
local x, y, z = tonumber(args[1]), tonumber(args[2]), tonumber(args[3])
if not (x and y and z) or #args > 3 then
  print("Usage: goto <x> <y> <z>")
  return
end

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
  printError("A Docking Clamp holds the vessel. Undock it first.")
  return
end
local pilot = helm.getPilot()
if pilot then
  printError(pilot .. " sits at the Helm: a pilot flies, not this computer.")
  return
end

-- There: within half a block of the spot, slower than a tenth of a block a second (the ships guide's own goto).
local NEAR, STILL = 0.5, 0.1

print(string.format("Flying to %s %s %s. Hold Ctrl+T to stop.", tostring(x), tostring(y), tostring(z)))
helm.listen()
if not helm.holdPosition(x, y, z) then
  printError("The Helm did not take the command: a pilot sat down or a clamp holds the vessel.")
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

-- How the command ended, by the reason vr_autopilot_done gives. A word not here is an end too.
local ends = {
  cleared = "The autopilot was cleared.",
  replaced = "Another command, or another computer, took the Helm.",
  pilot = "A pilot took the Helm.",
  script_lost = "The Helm stopped hearing from this computer.",
  docked = "A Docking Clamp took the vessel.",
}

-- Says what the Helm does once this computer goes silent: it soon treats the script as lost.
local function afterwards()
  if helm.getOnScriptLoss() == "coast" then
    print("In a few seconds the Helm lets go and the vessel coasts.")
  else
    print("In a few seconds the Helm holds the vessel still, until a pilot sits or a script flies it.")
  end
end

-- Ends that leave this computer the Helm's script, gone silent: the Helm soon treats it as lost and does what it was told to then.
local stillOurs = { cleared = true }

local function ended(reason)
  print()
  print(ends[reason] or ("The autopilot ended: " .. tostring(reason) .. "."))
  if stillOurs[reason] then
    afterwards()
  end
end

local timer = os.startTimer(0)
while true do
  local event, a1, a2, a3, a4 = os.pullEventRaw()
  if event == "terminate" then
    helm.clearAutopilot()
    print()
    print("Stopped.")
    afterwards()
    return
  elseif event == "timer" and a1 == timer then
    -- Speaks for the Helm's dead man's switch without a new command (the hold flies the dampener itself), and only while this
    -- computer flies: setDampener would take the Helm back from a pilot or a computer that just took it.
    if helm.hasControl() then
      helm.setDampener(true)
    end
    local over = helm.getLastAutopilotEnd()
    if serial and over and over.serial == serial then
      ended(over.reason)
      return
    end
    local at, moving = helm.getPosition(), helm.getVelocity()
    if not at then
      show("The Helm cannot read where the vessel is")
    else
      local far = math.sqrt((at.x - x) ^ 2 + (at.y - y) ^ 2 + (at.z - z) ^ 2)
      local speed = moving and moving.speed or 0
      if far < NEAR and speed < STILL then
        print()
        print("There: within half a block of the spot.")
        afterwards()
        return
      end
      show(string.format("%.1f blocks to go, at %.1f blocks a second", far, speed))
    end
    timer = os.startTimer(1)
  elseif event == "vr_autopilot_done" and a2 == "holdPosition" and (not serial or a4 == serial) then
    ended(a3)
    return
  end
end
