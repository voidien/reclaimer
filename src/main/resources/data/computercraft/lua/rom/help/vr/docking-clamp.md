# Docking Clamp

What sneak-use and redstone do. A Docking Collar has the same functions and events, at the piece of its ring with the brass box; `getStatus()` is `failed` while a piece of the ring is missing, and `release()` at a collar docked to another collar lets go whichever of the two holds.

- `isDocked()`: whether a ship is docked
- `getDockedName()`: the docked ship's name, or `""`
- `getStatus()`: what the clamp last did or found: `idle`, `not_on_ship`, `no_visitor`, `misaligned`, `blocked`, `docked`, `kept` (a rock kept a ship), `released`, `empty`, `lost` (a kept rock drifted off while not loaded, or its ship was removed for good), `failed`
- `dock()`: docks the ship touching the clamp's face, or keeps a rock there a ship when `getKeepRocks()`; returns the status
- `release()`: lets the docked ship, or the kept rock, go; returns the status. On a powered clamp it stays let go: the power takes no ship again until it goes off and on, or nothing touches the face
- `getKeepRocks()`, `setKeepRocks(keep)`: whether a loose rock at the face (one a tug towed or let go, or a piece that broke off) is kept a ship, held fast as it lies at any angle, rather than docked as blocks; a vessel docks as blocks either way. Off at first, saved; a use with an empty hand changes it too. A change is for the next rock
- `getFilling()`: what a pipe at the clamp fills aboard the docked ship, as a table, or `nil` with none docked: `state` (`stopped` by a computer, `idle`, `filling`, `full`, `no_tank` when no tank aboard takes the fluid; set to unload, `unloading` or `empty`), `name` (the last fluid pushed in, or taken out, since this ship docked, left out before there was one) and for dust `dust` (its kind), `rate` (millibuckets a second going across), `amount` and `capacity` (millibuckets of that fluid aboard, and the room of the tanks that hold it or would take it); and `power`, a table of what a cable there charges: `state` (`stopped`, `idle`, `charging`, `full`, `no_battery` when nothing aboard takes any; set to unload, `unloading` or `empty`), `rate` (Forge Energy a second going across), `amount` and `capacity` (Forge Energy aboard, and the room for it, in the batteries and other blocks it charges; set to unload, in the batteries alone)
- `isFillOn()`, `setFillOn(on)`: whether a pipe may fill the docked ship's tanks and a cable charge its batteries. On at first; off, it takes no fluid and no power, from this ship to the next, until it is set on again. Saved
- `isUnloading()`, `setUnloading(on)`: whether it unloads the docked ship: a pipe then takes out of its tanks and a cable out of its batteries, and neither puts any in. Off at first; it stays as set, from this ship to the next. A wrench used on the block does the same. A Crafts & Additions connector already at the block keeps its mode: wrench it to Pull. Saved
- `getKeptBlocks()`: how many blocks the rock kept a ship has, or 0. A kept rock is not docked: `isDocked()` is false and no `vr_docked` is told
- `listen()`, `stopListening()`: starts and ends this computer's events from the clamp (see "Events" at the top)

Events, after `listen()`:

- `vr_docked`: the ship's name, or `""` for a ship never named; the clamp has docked a ship, by redstone, a hand or a computer. The docked ship's own Helm is told too, with the station's name (the Helm's events above)
- `vr_undocked`: the ship's name, or `""`; the clamp has let its ship go. A clamp that is broken lets its ship go too, but has no computer left to tell
- `vr_rock_kept`: how many blocks the rock has; the clamp, set to keep rocks, has taken one as a ship (not docked: no `vr_docked`)
- `vr_rock_let_go`: why: `"released"` (redstone, a hand or a computer) or `"lost"` (the rock's ship was removed, or drifted off while unloaded); the clamp has let its kept rock go, which stays a ship. A broken clamp lets go too, with no computer left to tell

```lua
-- Greets each ship that docks, on a monitor.
local clamp = peripheral.find("void_reclaimer:docking_clamp")
local screen = peripheral.find("monitor")
clamp.listen()
while true do
  local event, side, name = os.pullEvent()
  if event == "vr_docked" then
    screen.clear() screen.setCursorPos(1, 1) screen.write("Docked: " .. (name ~= "" and name or "a ship"))
  elseif event == "vr_undocked" then
    screen.clear()
  end
end
```
