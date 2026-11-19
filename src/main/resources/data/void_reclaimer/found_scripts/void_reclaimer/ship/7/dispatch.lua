-- dispatch
--
-- Saved with the log called "Manifest". Its keeper could not take the seeds home. It could still send things.
--
-- I sealed the vaults and I could not carry what was in them. A railgun can. This fires whatever a railgun holds at its
-- Catcher, one crate at a time, and waits to hear that the Catcher has it before it fires again: a crate fired at a
-- Catcher that is still busy is a crate lost. When one comes down beside the Catcher, or never comes, it says so, and
-- keeps the count of what was sent and what was caught. A gun that cannot fire says why, once, and is asked again.
--
-- You need: a computer; a Cargo Railgun and a Railgun Catcher, each beside it or joined to it by a wired modem and
-- switched on by a right-click. The gun needs power, something in its hold and its Catcher set as its target.
--
-- Use:   dispatch           fire whenever a gun can, asking again every 5 seconds
--        dispatch 20        ask again every 20 seconds
--
-- With more than one gun, each takes its turn, and the next crate waits for the last. Hold Ctrl+T to stop.
-- Please take the seeds home. We couldn't.

local every = tonumber((...)) or 5
if every < 1 then every = 1 end

local WAIT = 60

local reasons = {
  empty = "its hold is empty",
  no_target = "it has no Catcher to aim at",
  out_of_range = "its Catcher is out of range",
  no_energy = "it has no energy",
  reloading = "it is reloading",
  refused = "something refused the shot",
}

local guns, catchers = {}, {}
for _, name in ipairs(peripheral.getNames()) do
  if peripheral.hasType(name, "void_reclaimer:cargo_railgun") then
    guns[#guns + 1] = name
  elseif peripheral.hasType(name, "void_reclaimer:railgun_catcher") then
    catchers[#catchers + 1] = name
  end
end
table.sort(guns)
table.sort(catchers)

if #guns == 0 then
  printError("dispatch: no Cargo Railgun on this network")
  return
end
if #catchers == 0 then
  printError("dispatch: no Railgun Catcher on this network")
  return
end

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

local sent, caught = 0, 0
local said = {}

local function waits(name, why)
  if said[name] ~= why then
    said[name] = why
    print(("%s waits: %s."):format(name, reasons[why] or tostring(why)))
  end
end

local function landing()
  local timer = os.startTimer(WAIT)
  while true do
    local event, a, b = os.pullEvent()
    if event == "vr_railgun_arrived" then
      for _, name in ipairs(catchers) do
        if name == a then return name, b end
      end
    elseif event == "timer" and a == timer then
      return nil
    end
  end
end

local function dispatch(name)
  local gun = peripheral.wrap(name)
  local ready, why = gun.canFire()
  if not ready then
    waits(name, why)
    return false
  end
  -- Asked before the shot, not after: a call to a block waits for the next tick, and an event that comes while it waits is lost,
  -- which a crate fired at a Catcher a few blocks away does.
  local target = gun.getTarget()
  local fired, refusal = gun.fire()
  if not fired then
    waits(name, refusal)
    return false
  end
  said[name] = nil
  sent = sent + 1
  print(("%s fired at %s."):format(name, target and ("%d, %d, %d"):format(target.x, target.y, target.z) or "its Catcher"))
  local where, whole = landing()
  if where == nil then
    print(("No word of it after %d seconds. %d sent, %d caught."):format(WAIT, sent, caught))
  elseif whole then
    caught = caught + 1
    print(("%s caught it. %d sent, %d caught."):format(where, sent, caught))
  else
    print(("It came down beside %s, or was knocked off course. %d sent, %d caught."):format(where, sent, caught))
  end
  return true
end

local function run()
  while true do
    local worked = false
    for _, name in ipairs(guns) do
      if dispatch(name) then worked = true end
    end
    if not worked then sleep(every) end
  end
end

print(("Dispatching from %s to %s. Hold Ctrl+T to stop."):format(plural(#guns, "gun"), plural(#catchers, "catcher")))
for _, name in ipairs(catchers) do peripheral.wrap(name).listen() end
local ok, err = pcall(run)
for _, name in ipairs(catchers) do pcall(function() peripheral.wrap(name).stopListening() end) end
print(("Stopped. %d sent, %d caught."):format(sent, caught))
if not ok and err ~= "Terminated" then error(err, 0) end
