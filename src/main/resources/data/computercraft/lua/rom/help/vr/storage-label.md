# Storage Label

A plate on a container with a filter slot, plain or marked as an overflow. A computer reads any label. It sets and clears plain items only: a Create filter in the slot (a List, Attribute or Package Filter) is a real item, which a hand puts in and takes out. What it shows counts at once: a Fabricator whose storage the container is in puts what matches there first, and what matches an overflow only when no label and no container holding it already takes it. A blank label does nothing. An overflow with nothing in the slot takes everything that is left.

- `getFilter()`: `nil` for a blank label, `nil` and `"unread"` for one whose filter can't be read (its mod is gone; such a label takes nothing until a filter is set), or `{ name, displayName, filterItem }`: the item's id, its name as shown, and whether it is a real Create filter
- `setFilter(item)`: shows the plain item with this id, such as `"minecraft:iron_ingot"`; true when it is set, false (nothing changes) while the slot holds a real filter. An error for an unknown item and for a filter item
- `clearFilter()`: blanks the label; false (nothing changes) while the slot holds a real filter, or the label keeps one that can't be read
- `isOverflow()`: whether the label is marked as an overflow
- `setOverflow(overflow)`: marks it (true) or takes the mark off (false), as a wrench does; the filter stays

```lua
local label = peripheral.wrap("top")
if not label.setFilter("minecraft:iron_ingot") then
  print("A real filter is in the way: " .. label.getFilter().displayName)
end
```
