-- braking
--
-- Saved with the log called "Last Burn", beside last-burn, formation and fuel-gauge: the same hand. I wrote this one for the
-- last run in, to know how far out to start the burn. It told me forty seconds and eight hundred blocks to stop a ship that
-- stops in two seconds and forty blocks, and I believed it, and I started the burn so far out that I had spent my correction
-- before I got there. The numbers come out too big, every time, by the same amount. I have looked at it for an evening
-- and I cannot see it. You can.
--
-- What it was for: say how long the ship needs to stop and how far it goes while it does, from its speed and the most the
-- thrusters can push, so you know how far out the burn has to start. Start it that far out at the latest, and a little
-- further to keep one correction back. It also says when that burn, at the most the thrusters can push, would pull the
-- blocks harder than the load they hold, in g: one g is 32 blocks per second, each second.
--
-- You need: a computer on the vessel, beside its Helm or joined to it by a wired modem.
--
-- Use:   braking
--
-- If the numbers look too big, check the units. The speed is in blocks for each second. Say what unit the push is in, then
-- read what is done to it before it is used, out loud, one word at a time.

local helm = peripheral.find("void_reclaimer:helm")
if not helm then
  printError("braking: no Helm found. Put this computer beside one, or on its wired network.")
  return
end
if not helm.isOnShip() then
  printError("braking: this Helm is not built into a ship, so there is nothing to stop.")
  return
end

local speed = helm.getVelocity().speed
-- The most the thrusters can speed the ship up in any one way, in blocks per second, each second.
local push = helm.getAcceleration() / 20

if push <= 0 then
  print("The thrusters give no push I can read, so there is no figure to give.")
  return
end
if speed < 0.05 then
  print("At rest: nothing to stop.")
  return
end

local seconds = speed / push
local blocks = math.ceil(speed * speed / (2 * push))

print(("Speed: %.1f blocks per second."):format(speed))
print(("Push: %.1f blocks per second, each second, at the most."):format(push))
print(("To stop: %.1f seconds and %d %s at best. Start the burn that far out, and further to keep one correction back."):format(seconds, blocks, blocks == 1 and "block" or "blocks"))

-- The blocks wear when the load they feel stays over what they hold. Helm.getG().limit is that load in g (0 when it does not wear).
local limit = helm.getG().limit
local pull = push / 32
if limit > 0 and pull > limit then
  print(("Warning: that burn pulls %.1f g at the most, over the %.0f g the blocks hold. Ease off."):format(pull, limit))
end
