## 2026-12-22: The screen says why an item did not go into the storage (`storage-label-feedback`)
- A put on a Fabricator's Storage tab that leaves something in the hand, from the cursor or by shift-click, says why in the status strip for five seconds: "No storage here for Gold Ingot", "No container takes Gold Ingot" or "No room left for Gold Ingot" (`StorageRefusal`, `FabricatorPutRefusedPayload`). The mouse on the strip adds what to do. A later put that goes in whole takes the line away.
- A Fabricator whose output goes into the storage says the same of what waits in its output, on the strip, on its goggles and in Jade (`FabricatorBlockEntity.keptOut`: the first slot the last push left something in; sent to the client, never saved). `fabricator info` prints it too.
- A container with a free slot that will not have the item (a shulker box offered another) is "No container takes", not "No room left".
- A Storage Label has goggles lines: the block it is on or "No storage behind it", what it is for (a filter item with Create's own summary), the overflow, and in red that its filter can't be read. The client is told that by a flag, `filter_unread`, never the filter.
- The plate's slot is only its middle now, as on Create's own blocks: Create hides the goggles while the crosshair is on a slot, and the slot was the whole plate, so the goggles never showed (found in the client look). A click beside the slot still sets the filter (`StorageLabelBlock.useItemOn`). Jade reads from anywhere on it.
- Computers: `isWaitingForRoom()` gives the reason (`no_storage`, `no_place`, `full`) and the item after its boolean when the output waits on the storage; `getFilter()` gives nil and `"unread"` for a filter it can't read. No new function names.
- The Codex page "Machines" ends with a paragraph on sorting.
- Tests: `StorageRefusalGameTests` (`aRefusedPutTellsTheMenuWhy`: each reason, and what each tip says to do then lets the item in; `theFabricatorSaysWhyItsOutputWaits`; `aLabelsGogglesSayWhatItIsOnAndFor`), `StorageRefusalTest`, `StorageRefusalLangTest`, `StorageRefusalStripTest`, and the changed answers in `CCStorageLabelGameTests` and `CCPeripheralGameTests`. All 26 faults put in by hand were caught, one of them only after the test got a case for it (a full barrel before the item with no place).
- CLIENTLINE
- Left: only the first waiting output slot is named when several wait for different reasons.
- Left: a Fabricator's display readouts (`ReadoutKinds`) do not show the reason.

## Decisions pending (for the owner)
- (n1222z-q-label-cc-reason) the two CC functions answer with more values, under the names they had.
- (n1222z-q-label-codex) the Codex "Machines" page tells the sorting rule in a last paragraph.
- (n1222z-da-label-reason-strip) the reason shows in the Fabricator's status strip for five seconds, not over the Storage tab's cells.
- (n1222z-da-label-slot-middle) the plate's slot is its middle, so the goggles read from the rest of it; a click anywhere on it still sets the filter.
