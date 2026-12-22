## 2026-12-22: The Storage Label, a plate that marks a container (`storage-label-block`)
- A new block, step 5 of the storage sorting plan: a thin dark steel plate that goes on any face of a container, with Create's own filter slot in the middle. **It sorts nothing yet**; the next PR makes the Fabricator and the player's unloading read it.
- The whole face takes a click. A plain item is shown and stays in the hand. A List, Attribute or Package Filter goes into the plate as the real item, comes back out with an empty hand, and drops once when the plate is broken.
- A wrench flips the overflow mark, also on the slot itself; the rim turns from cyan to brass and the action bar says "Overflow: on" or "Overflow: off". Sneaking with a wrench picks the plate up.
- It costs what the Storage Link Cable costs (1 plate, 2 Metallic and 4 Silicate dust for four, or 4 and 4 without a plate) and opens at First Dust.
- It stays where it is when its container goes. A station takes it along with its filter and mark, turned with the hull, and a Create contraption takes it with the block it is on.
- A filter of a mod that is gone is kept as saved, and the plate's own item carries it (extensibility rule 9).
- Computers: `getFilter`, `setFilter`, `clearFilter`, `isOverflow`, `setOverflow` (`docs/CC_PERIPHERALS.md`, "Storage Label"). They never replace a real filter.
- No far screen: the plate has no screen.
- Placeholder art: `block/storage_label.png` and `block/storage_label_overflow.png`.
- Tests: `StorageLabelGameTests` (reload and unreadable filters, hand and wrench, contraption), `StorageLabelShipGameTests` (every removal path, a station set down turned), `CCStorageLabelGameTests`.
- Client look: a wall of barrels with a blank, an iron, a List Filter, a blank overflow and a cobblestone overflow plate on the sides, tops and an end. The rims, the filter in the middle and Create's hint ("Click with item to replace") show; a wrench on the slot turned the brass rim cyan and said "Overflow: off".
- Known issues: none. (Create takes the enchantment and attribute components off any stack in a filter slot, here as in its own blocks; a name stays.)
- Left: the sorting itself (the Fabricator's output, the player's unloading), then the addon interface, the event and the config switch. A Ponder scene once it sorts.

Seen to fail: `tools/fault.py`, eleven faults: a kept filter not saved, a ghost kept beside a filter, the plate's item not giving back what it carried; a wrench's click going into the slot, only the middle of the face taking a click, the plate facing its container; a contraption holding the wrong side; a computer replacing a real filter, and putting one in; the filter left in the block a ship lifted; the plate not turned with the hull.

## Decisions pending (for the owner)
- (n1221r-q-label-cc) **What a computer may call on a Storage Label:** `getFilter`, `setFilter(item)`, `clearFilter`, `isOverflow` and `setOverflow(boolean)`. While a real Create filter is in the slot, `setFilter` and `clearFilter` return false instead of raising an error. Taken because scripts can test the answer without `pcall`.
- (n1221r-q-label-saved) **What a Storage Label saves:** the filter as Create saves it, the overflow mark in the block state, and a filter that can't be read under `kept_filter`. Taken because assembly, docking and blueprints already carry a block's state.
- (n1221r-q-label-art) **The two placeholder textures:** a dark steel plate with a cyan rim, and the same with a brass rim for overflow, drawn by hand to the look you described. Taken until real art replaces them.
