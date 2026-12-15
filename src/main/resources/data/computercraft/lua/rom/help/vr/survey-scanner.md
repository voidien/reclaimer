# Survey Scanner

A block with no power and no setup: the CC track's item 12, the Ore Prospector's reading as a block. It has no block entity, so CC finds it
through the block capability, as with the Sky Sensor. It reads the real blocks, through any rock, in chunks that are loaded, as the module
does, but lists every ore block and every rich rock block in reach, nearest first, where the module (and the Prospecting Turtle) marks the
nearest block of each ore. Pair it with Drilling Turtles for a mining loop. After a scan the block waits `getCooldown()` seconds (the config
`surveyCooldown`, 10) before it scans again; the wait is the block's own and is not saved, so a restart ends it.

- `scan()`: the ore blocks within `getRange()` blocks, nearest first, at most `getLimit()` of them, as a list of `{ x, y, z, block, distance }`: `x`, `y`, `z` are blocks from the scanner (x east, y up, z south), `block` is the block's id and `distance` its middle's distance from the scanner's. A mined block is gone from the next scan. On a vessel it is the world around the vessel's place; a scanner in a vessel's plot with no vessel reads an empty list. A scan starts the cooldown, even one that finds nothing; a scan during it is refused with the error `Cooling down: N s left`
- `getRange()`: how far `scan()` reaches, the config `prospectorRange` (128)
- `getLimit()`: how many blocks `scan()` lists at most, the config `surveyLimit` (64)
- `getCooldown()`: seconds until the block may `scan()` again, 0 when it may now

```lua
local scanner = peripheral.wrap("top")
for _, ore in ipairs(scanner.scan()) do
  print(ore.block, ore.x, ore.y, ore.z, string.format("%.1f", ore.distance))
end
```
