## Saves: the Cloud Siphon, the Spinner, the Steam Turbine, the Heater and the Payload Chamber keep a removed mod's items as saved (2026-12-01)
Answers n1201a-x-machine-unread ("Fix it next: the Anchor chest first, then the other nine"). The last branch: the five machines of `machine/`. The Station Anchor's chest was the first (`anchor-chest-unread`), the Data Monolith, the Terraforming Spire, the Probe Launcher and the Launch Controller the second (`machines-keep-unread`).
- **The bug:** each loaded its slots with NeoForge's `ItemStackHandler.deserializeNBT`, which skips a stack it can't read whole (an unknown item id, or a component from a removed mod), so the next save lost it, against extensibility rule 9. With `machines-keep-unread`, no block entity of ours loads an item handler that way but the Fabricator's output, which keeps what it can't read by a list of its own.
- **The fix, as the Anchor's:** each machine loads its slots with `SavedStacks.loadHandler` and saves them with `SavedStacks.saveHandler`. A stack it can't read is kept as saved, with its slot, and written back after the slots' own in the same `Items` list. Each is a keeping block (`KeepsUnread`, one list, under the key its slots are saved by: `inventory`, or `fuel` for the Heater), so `debug unreadable` lists what it keeps. When it breaks, a kept stack that can be read now drops with its slots, and the machine's item carries the rest (`kept_unread`): the five loot tables now copy that component and drop the item even when the machine is blown up while it keeps one (`dropSelfCarryingUnread`). Set down from that item, the machine keeps those stacks again. Emptied (Sable copies it into a ship and clears the old one), it keeps nothing, because the copy has it all.
- **Never sent to a client:** the Cloud Siphon, the Spinner and the Steam Turbine load inside Create's `read(tag, registries, clientPacket)` and send their slots to a client; what they keep is read and written only for a save (`!clientPacket`). The Heater and the Payload Chamber send their save as their update tag; it now carries their slots alone.
- **Slots that keep their places:** the Spinner's input and output, and the Steam Turbine's ice and fuel, are not alike, so they load with a new `SavedStacks.loadHandler(..., false)`: a stack saved for a slot it can't have (taken twice, or past the end) is kept as saved and drops when the machine breaks, never moved into the other slot. The Cloud Siphon's nine slots and the Payload Chamber's two are alike, and such a stack goes into a free one, as in the Anchor's chest.
- **Breaking a machine of `MachineBlock` (the Siphon, the Spinner, the Turbine):** it emptied the machine by `clearContent` once its slots had dropped, which would now also forget what it kept before its loot read it. It now drops what the machine kept and can read (`HoldsItems.dropKeptAsItBreaks`), drops its slots, and empties only them (`HoldsItems.emptySlots`); `clearContent` (Sable's) empties both.
- **The save, before and after:** each machine's slots are `{Size, Items: [{Slot: int, id, count, components?}, ...]}` as before, with a stack it can't read written back as it was saved, after the stacks it can read. Old saves load unchanged.
- **Tests:** `CreateMachineKeptItemsGameTests`, one GameTest a machine through `KeptHandlerChecks.check` (as in `machines-keep-unread`; the same file, so the two branches merge clean), and two more: a Spinner and a Steam Turbine saved with two coal for one slot keep the second as saved, the other slot empty, and drop both when broken.
- `runData` changed only the five loot tables. `fastTest` passed. GameTests `CreateMachineKeptItemsGameTests`, `KeptItemsGameTests`, `CloudSiphonGameTests`, `MachineGameTests`, `SteamTurbineGameTests`, `HeaterGameTests`, `MassDriverGameTests`, `GogglesGameTests`, `CCPeripheralGameTests` and `BasinRigGameTests`: all 154 passed. Not run: the Aeronautics suite's `StationGameTests`, whose Station Anchor empties its chest through `HoldsItems.super.clearContent()`, which now empties the same slots by way of `emptySlots`.
- Not seen in a client: no player text.

Seen to fail (`tools/fault.py`, one chain after the green run above, 13 of 13 caught):
- The Cloud Siphon loading by `deserializeNBT`: "inventory read as [1 minecraft:stick, 0 minecraft:air, ...]" (the message shows five of nine slots; the check that failed is the last, where the plain loader put the pickaxe stripped of its gone component).
- The Spinner loading by `deserializeNBT`: "inventory read as [1 minecraft:stick, 1 minecraft:iron_pickaxe]", and "the slots were written back as [{Slot:0,count:1,id:"minecraft:coal"}]" (the second coal lost).
- The Steam Turbine loading by `deserializeNBT`: the same two, its coal in slot 1.
- The Heater loading by `deserializeNBT`: "fuel read as [1 minecraft:iron_pickaxe]".
- The Payload Chamber loading by `deserializeNBT`: "inventory read as [1 minecraft:stick, 1 minecraft:iron_pickaxe]".
- The Spinner loading with `overflow`: "saved with two coal for slot 0, the slots read as [1 minecraft:coal, 1 minecraft:coal]" (the second moved into its output).
- The Steam Turbine loading with `overflow`: "saved with two coal for slot 1, the slots read as [1 minecraft:coal, 1 minecraft:coal]" (the second moved into its ice slot).
- `MachineBlock` emptying a broken machine by `clearContent` again: "broken by a player, its item carries {}", for the Siphon, the Spinner and the Turbine.
- No `dropKeptAsItBreaks` in `MachineBlock`: "saved full, the broken block dropped 9 sticks and 0 diamonds" (the Siphon; the Spinner and the Turbine 2), and "broken, the block dropped 1 coal".
- The Cloud Siphon sending what it keeps in its client packet: "a client was sent what the block keeps: {...}".
- The Payload Chamber's update tag sending its whole save: "a client was sent what the block keeps: {inventory:{Items:[..., gone_mod:part ...".
- The Heater's update tag sending its whole save: the same, under `fuel`.
- The Heater's loot table copying `custom_name` instead of `kept_unread`: "broken by a player, its item carries {}".

## Left
- The four of `machines-keep-unread` until that branch lands (`docs/known-issues/anchor-chest-unread.md` names them; whichever of the two lands second deletes it).

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- (n1201d-heater-clearable) **Make the Heater `Clearable`.** Every other block here that holds items is emptied by `clearContent` when Sable copies it into a ship (so our comments say), so nothing drops beside the copy. The Heater has none, so a copied Heater may drop its fuel (and now what it kept and can read) as well as carry it in the copy. Seen in our code only, not tried in a game; a few lines and a GameTest.
- (n1201d-no-plain-handler-load) **A fastTest scan for `deserializeNBT` in block entities.** Once both branches are in, only the Fabricator's output loads an item handler that way (beside its own kept list). A source scan like `KeepsUnreadTest`'s, naming that one exception, would stop a new block from losing a gone mod's items again.
