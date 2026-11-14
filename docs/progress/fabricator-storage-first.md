## Fabricator answers, PR 1: the storage pays before the body

The first of the Fabricator answers of 2026-11-14 (the owner's answer to the Running page row on "the body pays first, then the storage": the storage pays first, leaving the body's pockets for flying). `fabricator/PayPool.of` now lays the row out as copies of the storage's slots and then the body's live ones, so the earliest slot that fits, which a recipe's plan takes, is a chest's before a pocket's. `take` finds the storage's slots at the start of the row (`storageSlots()`; `bodySlots()` is the count at the end). `Fabricator.slots(inventory, storage)` and `predict` follow the same order, so the screen's count and the queue agree. A cancel still gives everything back to the body (the next PR gives each item back to where it came from).

Tests: `PayPoolTest` (`theStorageIsSpentBeforeTheBody`, `theBodyPaysWhatTheStorageLacks`; the old body-first test is replaced) and `FabricatorGameTests` (`aFabricatorPaysFromAChestTouchingIt` and `ourOwnRecipePaysItsItemsFromAChestTouchingIt` now expect the chest's items spent first).

## Decisions pending (for the owner)
- None: this is the owner's own answer (Running page, 2026-11-14).
