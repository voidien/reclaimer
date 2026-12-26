# Hangar Cradle

Any cradle of a pad answers for the whole pad.

- `getStatus()`: what the pad does: `empty`, `drawing` (a ship is on its way in), `parked`, `leaving` (a ship it let go has not left it yet), `off`; why it is no pad: `not_on_ship`, `uneven` (not a full rectangle), `oversize`; or why it does not take the ship over it: `station`, `held` (by a clamp, a tug, a rope and the like), `too_big`, `too_fast`, `askew`, `blocked`
- `isParked()`: whether a ship is parked
- `getShipName()`: the name of the ship parked, or of the one on its way in, or `""`
- `getPadSize()`: `{ long, short }`: the pad's two sides, in blocks
- `release()`: lets the parked ship go, with a push off the pad; returns `leaving`, `empty` with none parked, or `failed`. The pad takes no ship again until that one has left it
- `getFilling()`: what a pipe at any cradle of the pad fills aboard the parked ship, as a table, or `nil` with none parked: `state` (`stopped` by a computer, `idle`, `filling`, `full`, `no_tank` when no tank aboard takes the fluid; set to unload, `unloading` or `empty`), `name` (the last fluid pushed in, or taken out, since this ship parked, left out before there was one) and for dust `dust` (its kind), `rate` (millibuckets a second going across), `amount` and `capacity` (millibuckets of that fluid aboard, and the room of the tanks that hold it or would take it); and `power`, a table of what a cable there charges: `state` (`stopped`, `idle`, `charging`, `full`, `no_battery` when nothing aboard takes any; set to unload, `unloading` or `empty`), `rate` (Forge Energy a second going across), `amount` and `capacity` (Forge Energy aboard, and the room for it, in the batteries and other blocks it charges; set to unload, in the batteries alone)
- `isFillOn()`, `setFillOn(on)`: whether a pipe may fill the parked ship's tanks and a cable charge its batteries. On at first; off, it takes no fluid and no power, from this ship to the next, until it is set on again. Saved
- `isUnloading()`, `setUnloading(on)`: whether it unloads the parked ship: a pipe then takes out of its tanks and a cable out of its batteries, and neither puts any in. Off at first; it stays as set, from this ship to the next. A wrench used on the block does the same. A Crafts & Additions connector already at the block keeps its mode: wrench it to Pull. Saved
- `isOn()`, `setOn(on)`: whether the pad takes ships: neither switched off nor powered. `setOn` is what sneak-use does; a redstone signal at any cradle keeps the pad off either way. A ship parked stays parked while the pad is off, and can be let go
- `listen()`, `stopListening()`: starts and ends this computer's events from the pad (see "Events" at the top)

Events, after `listen()`:

- `vr_hangar_parked`: the ship's name, or `""` for a ship never named; the pad has parked a ship. The parked ship's own Helm is told too, with the station's or carrier's name (the Helm's events above): the clamp's two events are not told
- `vr_hangar_left`: the ship's name, or `""`; the pad has let its ship go: a computer, a hand, its pilot, or a broken cradle

```lua
-- Opens the bay's doors (redstone on the computer's back) while a ship comes or goes.
local pad = peripheral.find("void_reclaimer:hangar_cradle")
while true do
  local status = pad.getStatus()
  rs.setOutput("back", status == "drawing" or status == "leaving")
  sleep(0.5)
end
```
