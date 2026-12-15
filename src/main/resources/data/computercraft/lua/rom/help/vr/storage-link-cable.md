# Storage Link Cable

A block with no power and no setup, with no block entity, so CC finds it through the block capability, as with the Sky Sensor. It is the cable that carries a Fabricator's (or a Blueprint Printer's) storage link along: a container touching any cable of a run that touches the Fabricator counts as touching it, as far as the config `fabricator.cableBlocks` (64) cables. Read-only: the peripheral says what the run it is in reaches. Every place is an offset from this cable, not a position, as a block on a vessel has coordinates millions of blocks off the world's.

- `getNetwork()`: `{ cables, limit, truncated, linking, storage, readers }`: `cables` is how many cables the run has (at most `limit`), `truncated` is true when it goes on past the limit and the far cables are left out, `linking` is false while the config `fabricator.storageLinks` is off (then no Fabricator counts any of this); `storage` lists each container touching the run as `{ block, dx, dy, dz, slots }` (a double chest is two entries, though a Fabricator counts it once), and `readers` each Fabricator or Blueprint Printer touching the run as `{ block, dx, dy, dz }`, both nearest cable first

```lua
local cable = peripheral.wrap("top")
local net = cable.getNetwork()
print(net.cables .. " cables, " .. #net.storage .. " containers, " .. #net.readers .. " Fabricators")
for _, box in ipairs(net.storage) do
  print(box.block, box.dx, box.dy, box.dz, box.slots .. " slots")
end
```
