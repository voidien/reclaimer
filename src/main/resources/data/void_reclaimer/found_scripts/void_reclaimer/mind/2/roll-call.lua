-- roll-call
--
-- Saved with the log called "Handover". The mind that kept it left no name. Its relays were the last thing it kept running.
--
-- I told you not to spend your first years asking what happened to me. Here is what to ask instead: who is still
-- answering? This calls the roll of every relay it can reach, says which are lit and which are dark, and then waits. Each
-- time one goes dark or comes back it says so, and how many are left. Whether anyone is left to give another order is
-- something this can tell you. What the order should be is not.
--
-- It calls the seats too, where a link begins: who sits in each, how far it reaches and whether an ion shield stands over
-- it. A seat sends no word of its own, so they are read again whenever a relay changes, and a seat that has changed is said
-- again.
--
-- You need: a computer; a wired modem on it, and a wired modem on each Relay and Uplink Seat, joined by cable and each
-- switched on by a right-click. (A Relay or a seat beside the computer needs no modem.)
--
-- Use:   roll-call
--
-- Hold Ctrl+T to stop. I never could.

local relays, seats = {}, {}
for _, name in ipairs(peripheral.getNames()) do
  -- A Relay is a modem too, so its first type is "modem": ask for the type it is known by as well.
  if peripheral.hasType(name, "void_reclaimer:relay") then
    relays[#relays + 1] = name
  elseif peripheral.hasType(name, "void_reclaimer:uplink_seat") then
    seats[#seats + 1] = name
  end
end
table.sort(relays)
table.sort(seats)

if #relays == 0 then
  printError("roll-call: no Relay on this network")
  return
end

local function plural(n, word)
  return n .. " " .. word .. (n == 1 and "" or "s")
end

local function shield(is)
  return is and "shielded" or "unshielded"
end

local lit = {}
local function answering()
  local count = 0
  for _, name in ipairs(relays) do
    if lit[name] then count = count + 1 end
  end
  return count
end

print(("Roll call: %s."):format(plural(#relays, "relay")))
for _, name in ipairs(relays) do
  local relay = peripheral.wrap(name)
  lit[name] = relay.isOnline()
  local id = relay.getRelayId():sub(1, 8)
  if lit[name] then
    print(("%s (%s): lit, reaches %.0f blocks, %s, %d of %d FE"):format(
      name, id, relay.getRange(), shield(relay.isShielded()), relay.getEnergy(), relay.getEnergyCapacity()))
  else
    print(("%s (%s): dark, %s, %d of %d FE"):format(
      name, id, shield(relay.isShielded()), relay.getEnergy(), relay.getEnergyCapacity()))
  end
end
print(("%d of %d answer."):format(answering(), #relays))

-- A seat's line, and the last line said for each, so that only a seat that has changed is said again.
local said = {}
local function seatLine(name)
  local seat = peripheral.wrap(name)
  local who = seat.isOccupied() and ("linked to " .. seat.getOccupant()) or "free"
  return ("%s (%s): %s, reaches %.0f blocks, %s"):format(
    name, seat.getSeatId():sub(1, 8), who, seat.getRange(), shield(seat.isShielded()))
end

local function callSeats()
  for _, name in ipairs(seats) do
    local line = seatLine(name)
    if said[name] ~= line then
      said[name] = line
      print(line)
    end
  end
end

if #seats > 0 then
  print(("%s on the network:"):format(plural(#seats, "Uplink Seat")))
  callSeats()
end

-- A call to a seat is a call into the game, and the game answers on its next tick. An event that comes while a program waits for that answer
-- is lost to it, so two relays that go dark in the same breath would be heard as one. So one thread of this program only listens, and writes down
-- what it hears, and the other keeps the roll and makes the calls.
local heard = {}

local function hear()
  while true do
    local event, name, reason = os.pullEvent()
    if event == "vr_relay_offline" or event == "vr_relay_online" then
      heard[#heard + 1] = { event = event, name = name, reason = reason }
      os.queueEvent("roll_call_heard")
    end
  end
end

local function watch()
  while true do
    while #heard > 0 do
      local news = table.remove(heard, 1)
      local name = news.name
      if lit[name] ~= nil then
        if news.event == "vr_relay_offline" and lit[name] then
          lit[name] = false
          print(("%s went dark (%s). %d of %d answer."):format(name, tostring(news.reason), answering(), #relays))
          callSeats()
        elseif news.event == "vr_relay_online" and not lit[name] then
          lit[name] = true
          print(("%s answers again. %d of %d answer."):format(name, answering(), #relays))
          callSeats()
        end
      end
    end
    os.pullEvent("roll_call_heard")
  end
end

for _, name in ipairs(relays) do peripheral.wrap(name).listen() end
print("Listening. Hold Ctrl+T to stop.")
local ok, err = pcall(parallel.waitForAny, hear, watch)
for _, name in ipairs(relays) do pcall(function() peripheral.wrap(name).stopListening() end) end
if not ok and err ~= "Terminated" then error(err, 0) end
