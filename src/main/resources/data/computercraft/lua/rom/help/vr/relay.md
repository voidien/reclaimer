# Relay

A Relay is a modem: `peripheral.getType` answers `modem` first, so `rednet` and every script that looks for a modem work over the relay network, and `peripheral.find("void_reclaimer:relay")` and `peripheral.hasType(name, "void_reclaimer:relay")` still find it as a Relay (its second type). A script that compared `peripheral.getType(name)` to `"void_reclaimer:relay"` has to ask `hasType` instead, and on a wired network a Relay is named `modem_N`, not `void_reclaimer:relay_N`. The rest is read-only, but for `listen()`: a relay does nothing but run, and it runs while it has power.

A message goes from a computer on one Relay to every other computer with that channel open on a relay that has power and that a chain of relays with power reaches from the sender (each hop within a relay's range, which the Dyson Sphere grows). A relay with no power sends and hears nothing. A storm thins a hop near the edge of a relay's range and takes a weak one down; a chain shielded from end to end (an Ion Shield Upgrade on each relay) keeps the storm off. The `modem_message` event is CC's own: `modem_message`, the name the computer knows the relay by, the channel, the reply channel, the message and the distance in blocks between the two relays (0 on the same relay). A computer never hears itself; another on the same relay does. Open channels belong to the computer and are forgotten when it starts again, as on CC's own modem. Not built yet: the link-lost event (it waits for the remote ships of the CC track's item 2), and a computer aboard a remote shell (a parked shell's pack is never ticked).

- `open(channel)`, `close(channel)`, `closeAll()`: opens or closes a channel, 0 to 65535, 128 at a time; `closeAll()` closes this computer's channels on this relay
- `isOpen(channel)`: whether this computer has the channel open on this relay
- `transmit(channel, replyChannel, message)`: sends `message` (any value a modem takes) to the computers that hear it, and takes a few FE (config `relayModemMessageFe`, 5; 0 makes it free) from this Relay's buffer, heard or not; a Relay too low to pay and still run its next tick sends nothing; answers nothing
- `isWireless()`: true: a relay's modem is a radio
- `getRelayId()`: the relay's id, which it keeps for good
- `isShielded()`: whether it has an Ion Shield Upgrade
- `isOnline()`: whether it has power; a dark relay passes nothing on
- `getRange()`: how far it reaches now, in blocks, while it has power
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in the buffer, and its size
- `getEnergyUse()`: Forge Energy it uses each tick while it runs
- `getRelayCount()`: how many relays this dimension knows
- `listen()`, `stopListening()`: starts and ends this computer's events from the relay (see "Events" at the top)

Events, after `listen()`:

- `vr_relay_offline`: why: `unpowered`, the only reason today (a storm thins a link, but darkens no relay); the relay ran out of Forge Energy and went dark
- `vr_relay_online`: none; the relay has power again and runs

```lua
-- Switches a backup generator on (redstone at the back) while the relay is dark.
local relay = peripheral.find("void_reclaimer:relay")
relay.listen()
redstone.setOutput("back", not relay.isOnline())
while true do
  local event = os.pullEvent()
  if event == "vr_relay_offline" then redstone.setOutput("back", true)
  elseif event == "vr_relay_online" then redstone.setOutput("back", false) end
end
```

```lua
-- Two computers, each beside (or on a wired network with) its own Relay, talk by rednet over the relay network.
-- The first computer:
peripheral.find("modem", rednet.open)          -- the Relay is a modem
rednet.broadcast("station: all clear")
-- The other computer, in range of a chain of relays with power from the first:
peripheral.find("modem", rednet.open)
local from, message = rednet.receive(5)        -- from is the first computer's id
print(from, message)
```
