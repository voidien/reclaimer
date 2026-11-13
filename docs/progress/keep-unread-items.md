## Blocks keep the items they can't read, as saved (extensibility rule 9, 2026-11-13)
Six blocks read their saved items with `ContainerHelper.loadAllItems` or `ItemStack.parseOptional`, which drop an item from a mod that has gone and read a known item with a gone mod's component stripped of it (the first fault below shows an iron pickaxe coming back without its component). Both losses were for good: the next save wrote the slot empty, or the stripped stack. Now:

- **`registry/SavedStacks`**, a shared helper (the block half of i144). `readWhole` reads a stack strictly, with `ItemStack.CODEC` and no partial result. `fill` puts saved entries into slots. A stack read whole goes in its own slot. If that slot is taken, it goes in the first empty slot that no kept stack was saved in. An entry that can't be read, or has no room, comes back as saved, slot and all. `loadItems` and `saveItems` do this for the `Items` list a container writes, with what was kept written after the rest.
- **Station Core:** both its plain slots (`Items`) and the slots past 256 (`more_items`) keep what they can't read, each in its own list.
- **Relic Locker** and the **Cargo Railgun's and Catcher's crate** (`RailgunEnd`): their `Items`.
- **Fabricator pattern:** a ghost it can't read is kept with its `Slot` until that cell is laid again or emptied. While one is kept, the pattern runs no recipe: read as an empty cell, it ran another recipe (the fault below matched the test pack's `fabricator/picker`).
- **Link Relay** and **Uplink Seat:** an ion shield that can't be read waits under the new key `kept_ion_shields`. If one is put in meanwhile, it takes the slot. A kept shield that can be read again goes into an empty slot at the next load.
- A slot that looks empty can be filled meanwhile. The kept stack then waits until it can be read and there is an empty slot for it, and it never goes into a slot another kept stack was saved in.
- `FabricatorBlockEntity.readWhole` now calls the shared one.
- **An entry that holds nothing** (an empty tag, air, a count under one) is let go rather than kept for ever.
- **Breaking one:** the Station Core and the Relic Locker drop, with their slots, what they kept that can be read by then (`SavedStacks.dropKept`); the Relay and the Uplink Seat add such shields to their drops (`IonShields.withUpgrade`, `IonShieldable.keptIonShields`). What still can't be read can't become an item and goes with the block, logged with how many. The railgun's spill sends what it kept with the rest of the crate, as saved, since a flight carries saved tags; launching sends only what it can read.
- **`clearContent` clears what is kept too,** in the Station Core, the Relic Locker and the railgun: Sable empties a block it has copied into a ship before it removes it, and the break would otherwise drop a second copy.
- **The client is never sent what is kept** (the reviewer's finding): the Relay's update tag leaves `kept_ion_shields` out, and the Fabricator's sends only the cells it can read, with `pattern_kept`, their count, so the client's `keepsPatternCells()` is true too and `FabricatorScreen` shows and queues no recipe while a cell is kept. Without it, every client update logged the kept stacks as a warning. The Uplink Seat sends no update tag.
- **A pattern ghost whose cell is taken stays kept** rather than move to another cell, which would lay out another recipe (`SavedStacks.loadItems(..., overflow false)`).

**Tests:** `KeptItemsGameTests` (10), at x 410,000 to 419,000. One per block (6): each loads a save holding a gone mod's item, a pickaxe with a gone mod's component and a readable stack that has lost its slot. It checks what reads, what is kept, and that the kept ones are written back whole. It then puts an item into a kept stack's slot and checks a save and a load keep both. The Station Core's also lets go of three entries that hold nothing; the pattern's checks the update tag and a ghost whose cell is taken. Four more break a block: a Relic Locker and a Station Core saved full drop the stack they had no room for, and nothing kept when emptied first; a Relay drops its kept shield and never sends it to the client; a railgun's spill carries its kept stacks whole.

**Seen to fail (`tools/fault.py`, 8 of 8 caught):**
- the lenient read (`ItemStack.parse`) fails all five container and shield tests, with the pickaxe read stripped;
- kept entries not written back fails four;
- overflow allowed into a kept stack's slot fails the three plain containers;
- a pattern with a kept cell allowed a recipe fails the pattern test;
- a laid cell that doesn't drop its kept ghost fails the pattern test;
- the Relay's and the Uplink Seat's kept shields not saved fail their tests;
- the Station Core's far slots not kept fail its test.

**Seen to fail after the review fixes (`tools/fault.py`, 11 of 11 caught):**
- entries that hold nothing not let go: the Station Core test writes back the count-0 stick, the empty tag and the air;
- the pattern loaded with overflow on fails the pattern test (the ghost over the taken cell moves);
- the pattern not rewritten in the update tag, and `pattern_kept` not read, each fail the pattern test's update-tag check;
- the Relic Locker's and the Station Core's `dropKept` calls removed each fail their break test;
- their `clearContent` not clearing what is kept each fail the emptied-first half of their break test;
- the Relay's update tag keeping `kept_ion_shields` fails the Relay break test;
- `IonShields.withUpgrade` not adding kept shields fails it too;
- the railgun's spill not adding its kept stacks fails the railgun break test.

## Known issues
- **Breaking one of these blocks loses what it keeps that still can't be read:** it can't drop as an item. It is logged, with how many. The Fabricator's unread output does the same, and its goggles say so first; these blocks' goggles don't (an idea below).
- **A Relic Locker given a loot table later** (a command) writes the loot table in place of its items and loses what it kept, as vanilla loses the items themselves then.
- No restart test: the tests go through `saveCustomOnly` and `loadCustomOnly`, the same `saveAdditional` and `loadAdditional` a chunk save calls. The railgun's spill sends its kept stacks in the same due row as the rest of the crate (`railgun/CLAUDE.md`), so no new save order: the restart tests of a spill cover it.
- Until `keep-unread-reads` lands, a crate spilled with a kept stack in it is opened with the lenient read (`CargoCrate.interact`), which strips a gone component, as every crate did before.
- Still lenient, next PR (`keep-unread-reads`): `RailgunFlights.readable`, `CargoCrate.interact`, `Wrecks.salvage`, `BodySnapshot.stacks` (a joined half's unreadable items are lost) and `IssuedParts.withoutIssued` read with `ItemStack.parseOptional`, which reads a stack stripped of a gone component.

## Ideas for the owner
- **A readout of kept stacks:** `/void debug kept <pos>`, or a goggles line like the Fabricator's "can't be read" count, so a player sees what a block holds unseen before breaking it (the reviewer's idea).
- **Bring kept stacks back on a tick,** as the Fabricator's `bringBackReadable` does, not only at the next load, once their mod is back and there is room (the reviewer's idea).
- **Sneak-use with an empty hand takes an ion shield out** of a Relay or an Uplink Seat, without breaking it (the reviewer's idea).
