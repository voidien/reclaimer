-- fuel-gauge
--
-- Saved with the log called "Last Burn", beside last-burn and formation: the same hand, and not at its best. I changed one line
-- the night before the last burn, meaning to tidy it, and I never looked at it again. It does not run. I know which line, and I
-- could not make myself open it. You can.
--
-- What it was for: read the Helm's tanks and say, in plain words, how much fuel and how much energy the ship has, and tell you
-- when either is under a quarter. Keep one correction back was always the rule. This only tells you when you are standing on it.
--
-- You need: a computer on the vessel, beside its Helm or joined to it by a wired modem.
--
-- Use:   fuel-gauge
--
-- If it stops with an error, read the line that asks the Helm for its supplies. A Helm's functions are things you call.

local helm = peripheral.find("void_reclaimer:helm")
if not helm then
  printError("fuel-gauge: no Helm found. Put this computer beside one, or on its wired network.")
  return
end

local supplies = helm.getSupplies

local function say(name, have, capacity)
  if capacity <= 0 then
    print(("%s: none aboard."):format(name))
    return
  end
  local share = math.floor(100 * have / capacity + 0.5)
  local line = ("%s: %d of %d (%d%%)"):format(name, math.floor(have), math.floor(capacity), share)
  if share < 25 then
    line = line .. ". Under a quarter: keep one correction back."
  end
  print(line)
end

say("Fuel", supplies.fuel, supplies.fuelCapacity)
say("Energy", supplies.energy, supplies.energyCapacity)
