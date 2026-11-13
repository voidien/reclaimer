## Blocks keep the items they can't read, as saved (extensibility rule 9, 2026-11-13)
Six blocks read their saved items with `ContainerHelper.loadAllItems` or `ItemStack.parseOptional`, which drop an item from a mod that has gone and read a known item with a gone mod's component stripped of it (the first fault below shows an iron pickaxe coming back without its component). Both losses were for good: the next save wrote the slot empty, or the stripped stack. Now:

- **`registry/SavedStacks`**, a shared helper (the block half of i144). `readWhole` reads a stack strictly, with `ItemStack.CODEC` and no partial result. `fill` puts saved entries into slots. A stack read whole goes in its own slot. If that slot is taken, it goes in the first empty slot that no kept stack was saved in. An entry that can't be read, or has no room, comes back as saved, slot and all. `loadItems` and `saveItems` do this for the `Items` list a container writes, with what was kept written after the rest.
- **Station Core:** both its plain slots (`Items`) and the slots past 256 (`more_items`) keep what they can't read, each in its own list.
- **Relic Locker** and the **Cargo Railgun's and Catcher's crate** (`RailgunEnd`): their `Items`.
- **Fabricator pattern:** a ghost it can't read is kept with its `Slot` until that cell is laid again or emptied. While one is kept, the pattern runs no recipe: read as an empty cell, it ran another recipe (the fault below matched the test pack's `fabricator/picker`).
- **Link Relay** and **Uplink Seat:** an ion shield that can't be read waits under the new key `kept_ion_shields`. If one is put in meanwhile, it takes the slot. A kept shield that can be read again goes into an empty slot at the next load.
- A slot that looks empty can be filled meanwhile. The kept stack then waits until it can be read and there is an empty slot for it, and it never goes into a slot another kept stack was saved in.
- `FabricatorBlockEntity.readWhole` now calls the shared one.

**Tests:** `KeptItemsGameTests`, one per block (6). Each loads a save holding a gone mod's item, a pickaxe with a gone mod's component and a readable stack that has lost its slot. It checks what reads, what is kept, and that the kept ones are written back whole. It then puts an item into a kept stack's slot and checks a save and a load keep both.

**Seen to fail (`tools/fault.py`, 8 of 8 caught):**
- the lenient read (`ItemStack.parse`) fails all five container and shield tests, with the pickaxe read stripped;
- kept entries not written back fails four;
- overflow allowed into a kept stack's slot fails the three plain containers;
- a pattern with a kept cell allowed a recipe fails the pattern test;
- a laid cell that doesn't drop its kept ghost fails the pattern test;
- the Relay's and the Uplink Seat's kept shields not saved fail their tests;
- the Station Core's far slots not kept fail its test.

## Known issues
- **Breaking one of these blocks loses what it keeps.** A stack that can't be read can't drop as an item. The Fabricator already does the same, and logs it. These six don't log yet.
- No restart test: the tests go through `saveCustomOnly` and `loadCustomOnly`, the same `saveAdditional` and `loadAdditional` a chunk save calls.
- Still lenient, next PR (`keep-unread-reads`): `RailgunFlights.readable`, `CargoCrate.interact`, `Wrecks.salvage`, `BodySnapshot.stacks` (a joined half's unreadable items are lost) and `IssuedParts.withoutIssued` read with `ItemStack.parseOptional`, which reads a stack stripped of a gone component.
