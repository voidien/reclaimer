# Cargo Railgun and Railgun Catcher

- `getLoad()`: how many of its 27 slots hold something
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy in the buffer, and its size
- `getRange()`: a railgun only: how far it reaches now, in blocks
- `getTarget()`: a railgun only: where its Catcher is, as `x`, `y` and `z`, or nothing
- `getReachable()`: a railgun only: the Catchers it can fire to, a list of tables: its own Catcher when it is in this world and in reach, then the Catcher of each live Cargo Relay launched for this railgun. Each has `dimension`, `x`, `y`, `z` (the Catcher's block, in a ship's own blocks aboard one), `linked` (`true` for the Catcher it is linked to now) and, through a relay, `relay`, the relay's id. A Sensor Card still makes the link: a script reads which Catcher in which world a gun serves
- `canFire()`: a railgun only: `true`, or `false` and why not: `empty`, `no_target`, `out_of_range`, `no_energy` or `reloading`
- `fire()`: a railgun only: fires all it holds: `true`, or `false` and why not, which can also be `refused`
- `listen()`, `stopListening()`: starts and ends this computer's events from it (see "Events" at the top)

Events, after `listen()`:

- `vr_railgun_fired`: its Catcher's `x`, `y` and `z`; how many stacks went; a railgun fires. A shot that was stopped or `refused` sends nothing
- `vr_railgun_arrived`: `true` if the Catcher caught the crate, `false` if it came down beside it or was knocked off course on the way; then the id of the Cargo Relay it came down through from the other world, or `nil` for a crate fired in this world; a Catcher only: a crate sent to it ends its flight
- `vr_relay_failing`: the Cargo Relay's id (a string), then the game ticks it has left; a Cargo Relay linking this railgun to its Catcher will fail soon: told at both ends, each in its own world, once, as its life falls to `railgun.relayWarnTicks` (72,000, an hour)

A dispatcher that fires again only when the last crate is in:

```lua
local gun, catcher = peripheral.wrap("left"), peripheral.wrap("void_reclaimer:railgun_0")
catcher.listen()
while true do
  if gun.fire() then
    local event, name, caught = os.pullEvent("vr_railgun_arrived")
    if not caught then print("a crate was lost") end
  else
    sleep(5)
  end
end
```
