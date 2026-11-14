## Fabricator step 3, PR 1: a job is paid from the storage touching it (2026-11-13)
The server half of "storage links". The screen, JEI, a computer and auto-crafting follow in their own PRs.

- **`fabricator/StorageLinks`** (new): the item handlers of the containers touching a Fabricator's six faces (a double chest touching with both halves once; nothing in an unloaded chunk). Config `fabricator.storageLinks` (on) and `fabricator.storageSlots` (2,048, the most slots looked through).
- **`fabricator/PayPool`** (new): the row a recipe's plan is made over, the body's live slots then copies of the storage's. `take(plan, spill)` tries each storage extraction first, then takes them for real (if a container gives less than it promised, what was taken goes back, and what no longer fits goes to `spill`), then shrinks the body. Nothing is paid unless all of it can be.
- **`Fabricator`:** `queue` (crafting recipes and our own) pays through the pool; a pool that refuses answers `MISSING_ITEMS` before energy or dust is spent. `predict` has an overload that counts what the storage holds, so JEI's "+" can foresee the same answer. Dust and energy still come from the body.
- **Tests:** `PayPoolTest` (7, in the full `test` task like the other tests that boot the game: the body first, storage alone, a short pool, a container that refuses, one that gives less than it promised, the slot limit, copies). `FabricatorGameTests`: `aFabricatorPaysFromAChestTouchingIt` (body first, the cancel into the body, a chest two blocks away, a named stack), `ourOwnRecipePaysItsItemsFromAChestTouchingIt`, `aFabricatorIgnoresStorageWhenLinksAreOff`; every queue in the class now also checks that `predict` with the storage agrees.
- **Fault checks (`tools/fault.py`, all 6 caught):** the crafting queue paying from the body alone and our own recipes' queue the same (`FabricatorGameTests`: the prediction and the queue disagreed); the config check removed; `predict` not counting the storage; the storage's first slot taken for the body's, and a rollback that did not put the taken items back (`PayPoolTest`).
- Docs: `docs/design/replicator-and-tools.md`, "Storage links".

### Decisions pending (for the owner; defaults taken alone)
- **What a "link" is: a container touching the Fabricator.** No tool, no cable, no range. Belts, funnels or a chain of chests reach farther, as in any Create factory. The other way: an explicit link, saved on the block (a linking item, a range, a list in the screen), which needs saved data and a UI.
- **The body pays first, then the storage.** What you carry is spent before the chest's. The other way round keeps your pockets for flying.
- **A cancel gives everything back to the body**, as before, including what the storage paid. The other way: put each item back where it came from (needs each job to remember it).
- **Another Fabricator's output counts as storage** (it is an item handler that gives): chaining by touching works. Excluding it needs a tag or a check.
- **Same filters as the body:** a damaged, enchanted or named stack in a chest is never spent.
