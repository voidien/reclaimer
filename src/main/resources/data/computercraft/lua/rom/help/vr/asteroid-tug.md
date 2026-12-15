# Asteroid Tug

What sneak-use and redstone do.

- `isHolding()`: whether the tug holds a rock
- `isHeldFast()`: whether the held rock is held fast now: `false` while the rock is not loaded, until the tug holds it again
- `getHeldBlocks()`: how many blocks the held rock had when grabbed, or `0`
- `getStatus()`: what the tug last did or found: `idle`, `not_on_ship`, `no_rock`, `too_big`, `refused` (a listener of `RockTowEvent.Grab` kept it from taking the rock), `holding`, `released`, `anchored` (a Docking Clamp took the held rock into its station, so the tug let it go), `empty`, `lost` (the rock drifted off while one of them was not loaded, or its ship was removed for good), `failed`
- `grab()`: grabs the rock touching the tug's face, up to `asteroids.tugMostBlocks` blocks; returns the status
- `release()`: lets the held rock go, drifting as it was; returns the status

```lua
-- Grabs whatever rock the tug touches, and says how big it was.
local tug = peripheral.find("void_reclaimer:asteroid_tug")
local status = tug.grab()
print(status == "holding" and ("Holding " .. tug.getHeldBlocks() .. " blocks") or status)
```
