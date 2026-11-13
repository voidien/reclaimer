## An item given slot by slot keeps out of the tool hand and locked slots (i054, 2026-11-13)
- The approved idea (i054): NeoForge's `ItemHandlerHelper.giveItemToPlayer` fills the inventory slot by slot through `PlayerMainInvWrapper`, past `InventoryLockMixin` (which only covers `Inventory#add`), so it could fill the empty hand that holds a tool module, switching the tool off, and locked slots too. The idea said nothing of ours called it; two things did: scrapping an artifact gives its Void Alloy that way (`ArtifactUse`), and so does the debug artifact command.
- A new mixin, `PlayerInvLockMixin`, refuses an insert into a slot that `InventoryLock.keepsOut` names: a locked slot, or the empty selected hand while a tool is active and another open slot is empty. That is the choice `Inventory#add` makes, so the hand still takes an item when nothing else is free. It covers `giveItemToPlayer`, its preferred slot, and any addon that fills the player's item handler.
- What no slot takes, `giveItemToPlayer` drops at the player, as it did when the inventory was full. A stack bigger than the open slots can hold drops its rest rather than filling the hand (the hand is passed over while another slot is empty, and it comes first); the player picks the rest up by `Inventory#add`, which may then use the hand.
- `docs/design/replicator-and-tools.md` (the tool-hand bullet) says so; `Salvage`'s comment no longer says `giveItemToPlayer` fills the hand. Its line leaves `docs/approved-ideas.md`.
- Test: `RelicSalvageGameTests.aGivenItemKeepsOutOfTheToolHandAndLockedSlots` (asked for the hand, an item goes to the first open slot; with every open slot full, the hand takes it; with the hand full too, no locked slot takes it and it is dropped).

## Decisions pending (for the owner)
None.
