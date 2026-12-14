-- intercept: turns this vessel toward the nearest vessel a Vessel Sensor aboard sees, then keeps pace with it, with the Helm's own
-- autopilot (faceDirection, then matchVelocity), until it is lost. Void Reclaimer. Run it on a computer aboard the vessel, beside
-- the Helm and the sensor or joined to them by a wired modem, with nobody at the Helm. Hold Ctrl+T to stop.

if select("#", ...) > 0 then
  print("Usage: intercept")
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
local sensor = peripheral.find("void_reclaimer:vessel_sensor")
if not sensor then
  printError("No Vessel Sensor found. Put one aboard beside this computer, or join them with a wired modem.")
  return
end

-- A Lua error from a block (out of power), without the place it was raised.
local function plain(message)
  return (tostring(message):gsub("^[^:]*:%d+: ", ""))
end

local ok, contacts = pcall(sensor.scan)
if not ok then
  printError("intercept: " .. plain(contacts))
  return
end
local contact = contacts[1]
if not contact then
  print("No vessel in reach of the Vessel Sensor.")
  return
end
local label = contact.name ~= "" and contact.name or "a vessel with no name"
-- One ray to it: a rock or another vessel between the two is in the way.
local hit
ok, hit = pcall(sensor.range, contact.x, contact.y, contact.z, contact.distance)
if not ok then
  printError("intercept: " .. plain(hit))
  return
end
if hit and hit.vessel ~= contact.name then
  printError(string.format("Something is in the way of %s: %s, %.0f blocks out.", label, hit.block, hit.distance))
  return
end

-- How a command ended, by the reason vr_autopilot_done gives. A word not here is an end too.
local ends = {
  out_of_range = "It is out of range now, or gone.",
  cleared = "The autopilot was cleared.",
  replaced = "Another command, or another computer, took the Helm.",
  pilot = "A pilot took the Helm.",
  script_lost = "The Helm stopped hearing from this computer.",
  docked = "A Docking Clamp took the vessel.",
}

local function afterwards()
  if helm.getOnScriptLoss() == "coast" then
    print("In a few seconds the Helm lets go and the vessel coasts.")
  else
    print("In a few seconds the Helm holds the vessel still, until a pilot sits or a script flies it.")
  end
end

-- Ends that leave this computer the Helm's script, gone silent: the Helm soon treats it as lost and does what it was told to then.
local stillOurs = { out_of_range = true, cleared = true }

local function ended(reason)
  print()
  print(ends[reason] or ("The autopilot ended: " .. tostring(reason) .. "."))
  if stillOurs[reason] then
    afterwards()
  end
end

-- Flies one command until done() says it is there (true), or until it ends or Ctrl+T stops it (false, said), speaking for the Helm's
-- dead man's switch each second and showing status() on one line.
local function fly(command, done, status)
  -- The number this command has, so its end can be read after the fact when the event for it is lost.
  local serial = (helm.getAutopilot() or {}).serial
  -- The status goes on the line the cursor is on now, written over each second.
  local _, row = term.getCursorPos()
  local function show(text)
    term.setCursorPos(1, row)
    term.clearLine()
    term.write(text)
  end
  local timer = os.startTimer(0)
  while true do
    local event, a1, a2, a3, a4 = os.pullEventRaw()
    if event == "terminate" then
      helm.clearAutopilot()
      print()
      print("Stopped.")
      afterwards()
      return false
    elseif event == "timer" and a1 == timer then
      -- setDampener renews the command without a new one, and only while this computer flies: it would take the Helm back from a pilot.
      if helm.hasControl() then
        helm.setDampener(true)
      end
      local over = helm.getLastAutopilotEnd()
      if serial and over and over.serial == serial then
        ended(over.reason)
        return false
      end
      if done() then
        return true
      end
      show(status())
      timer = os.startTimer(1)
    elseif event == "vr_autopilot_done" and a2 == command and (not serial or a4 == serial) then
      ended(a3)
      return false
    end
  end
end

print("Turning toward " .. label .. ". Hold Ctrl+T to stop.")
helm.listen()
if not helm.faceDirection(contact.x, contact.y, contact.z) then
  printError("The Helm did not take the command: a pilot sat down or a clamp holds the vessel.")
  return
end
local facing = fly("faceDirection", function()
  local now = helm.getAutopilot()
  return now ~= nil and now.reached == true
end, function()
  return "Turning toward " .. label
end)
if not facing then
  return
end
print()
if not helm.matchVelocity() then
  printError("No vessel in range to keep pace with any more.")
  return
end
local now = helm.getAutopilot() or {}
local kept = now.vessel == nil and label or (now.vessel ~= "" and now.vessel or "a vessel with no name")
print("Facing " .. label .. ". Keeping pace with " .. kept .. ".")
fly("matchVelocity", function()
  return false
end, function()
  local moving = helm.getVelocity()
  return string.format("Keeping pace at %.1f blocks a second", moving and moving.speed or 0)
end)
