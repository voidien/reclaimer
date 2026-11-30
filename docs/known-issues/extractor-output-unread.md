area: Black holes

The Matter Extractor's output and the items waiting for room in it do not keep a saved stack they can't read (extensibility rule 9): a black hole kind's loot table may give another mod's item, and if that mod is removed the stack is dropped as the extractor loads, as a Cloud Siphon's output drops one. The fix is the Relic Locker's (`registry/KeepsUnread`, `SavedStacks.loadItems` and `saveItems` for the output, a second kept list for the waiting stacks, carried by the block's item through its loot table). (Matter Extractor output, black holes Phase 6 PR 7, 2026-11-30)
