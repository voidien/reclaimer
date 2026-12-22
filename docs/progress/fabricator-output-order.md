## 2026-12-21: A Fabricator's output and a cancelled job's items go to the container that holds them already (`fabricator-output-order`)
- A Fabricator set to put its output into storage filled the nearest container with room. It fills one that already holds the item first, then any with room, as the Storage tab's put does since `storage-put-order` (the owner's answers on the storage sorting page, 2026-12-21). What finds no room stays in the output slots, as before.
- A cancelled job's storage part goes back in the same order (`StorageLinks.putBack`), and into any container with room when none holds the item now, so a job that took the last of a chest still gives it back to the storage. What is left goes to whoever cancels, or to the output for a computer, as before.
- One look at the storage serves a whole push: each container's slots are read at most once, not once for each of the nine output slots.
- Tests: `FabricatorModesGameTests.theOutputGoesToTheChestThatHoldsIt`, `outputThatFindsNoRoomStaysInTheSlots` and `aCancelledJobsItemsGoBackThoughTheirChestIsNowEmpty`.
- FAULTS_LINE
- Not seen in a client: no words or drawing changed.
- Left: the cost of a push aboard a very big ship was not measured. The debug push line still calls every push that moved nothing "the storage is full", which is right until labels can refuse an item.
