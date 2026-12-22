# Storage Label

A plate on a container with a filter slot, plain or marked as an overflow. A computer reads any label. It sets and clears plain items only: a Create filter in the slot (a List, Attribute or Package Filter) is a real item, which a hand puts in and takes out. The label steers no sorting yet.

- `getFilter()`: `nil` for a blank label, or `{ name, displayName, filterItem }`: the item's id, its name as shown, and whether it is a real Create filter
- `setFilter(item)`: shows the plain item with this id, such as `"minecraft:iron_ingot"`; true when it is set, false (nothing changes) while the slot holds a real filter. An error for an unknown item and for a filter item
- `clearFilter()`: blanks the label; false (nothing changes) while the slot holds a real filter
- `isOverflow()`: whether the label is marked as an overflow
- `setOverflow(overflow)`: marks it (true) or takes the mark off (false), as a wrench does; the filter stays

```lua
local label = peripheral.wrap("top")
if not label.setFilter("minecraft:iron_ingot") then
  print("A real filter is in the way: " .. label.getFilter().displayName)
end
```
