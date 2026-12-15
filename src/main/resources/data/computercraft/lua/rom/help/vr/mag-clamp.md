# Mag Clamp

What redstone does, and what it holds.

- `isOn()`: whether the clamp is on: turned on by a computer, or by redstone
- `getComputerOn()`, `setOn(on)`: whether a computer turned it on; turns it on or off from the computer (saved). It locks or lets go at its next look, within a quarter of a second
- `isLocked()`: whether the clamp holds a ship
- `isHeldFast()`: whether the held ship is held fast now: `false` while it is not loaded, until the clamp holds it again
- `isPulling()`: whether the clamp is pulling another ship in, one whose solid block lies in front of its face within reach (config `magClamp.range`, 4 blocks)
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy stored, and how much it holds: the pull takes config `magClamp.pullFePerTick` (10) each tick it pulls; holding takes none
- `getStatus()`: what the clamp last did or found: `idle`, `not_on_ship`, `nothing_there` (no other ship's solid block in front of its face within reach), `pulling`, `no_energy` (a ship to pull, but too little energy), `stalled` (the pull brought it no closer for 5 seconds: it stops and pays nothing until turned off and on), `locked`, `released`, `lost` (the held ship drifted off while one of them was not loaded, or was removed for good), `failed`, `refused` (an addon or a datapack's script kept it from locking on: `MagClampEvent.Lock` cancelled)
- `listen()`, `stopListening()`: starts and ends this computer's events from the clamp (see "Events" at the top)

Events, after `listen()`:

- `vr_mag_locked`: the held vessel's id, as text (`"<uuid>"`); the clamp holds a vessel: the joint is made. Told once per lock: not for a lock an addon refused, nor a look at a clamp already holding, nor a hold made again after a load
- `vr_mag_let_go`: why: `"released"` (turned off) or `"lost"` (the vessel drifted off while one of them was not loaded, was removed for good, or the clamp was carried to another level); then the vessel's id; the clamp has let its vessel go, which drifts on as it was. A broken clamp lets go too, with no computer left to tell

```lua
-- Waits for the clamp to catch something, then says what let go of it.
local clamp = peripheral.find("void_reclaimer:mag_clamp")
clamp.listen()
clamp.setOn(true)
local _, _, vessel = os.pullEvent("vr_mag_locked")
print("Holding " .. vessel)
local _, _, why = os.pullEvent("vr_mag_let_go")
print("Let go: " .. why)
```

```lua
-- Locks the clamp, and says whether it caught anything.
local clamp = peripheral.find("void_reclaimer:mag_clamp")
clamp.setOn(true)
sleep(0.5)
while clamp.isPulling() do sleep(0.25) end
print(clamp.isLocked() and "Locked on" or clamp.getStatus())
```
