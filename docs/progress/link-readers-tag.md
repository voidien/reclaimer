## Extension point: the block tag reads_storage_links, for machines that read a Storage Link Cable run (2026-12-01)
- Answers n1201a-x-link-readers ("Add the tag", as recommended).
- **What changed:** which blocks read a cable run is now the block tag `#void_reclaimer:reads_storage_links`, holding the Fabricator and the Blueprint Printer, in place of two checks by block class.
  - `StorageLinks.readsRuns` asks the tag. It decides which blocks a script's look at a run (`StorageLinks.reach`) lists as the run's readers, and which far screens hold the chunks of their run.
  - `StorageLinkCableBlock.joins` asks `readsRuns`, so a cable draws an arm toward any block in the tag.
  - An addon's machine in the tag reads its run with the public `StorageLinks.cablesAt` and `StorageLinks.stacks`, as ours do.
- **Tidy:** the javadoc for `cablesAt` had been left above `readsRuns`; it is back on `cablesAt`.
- **Docs:** the new row is in `docs/design/extension-points.md`, beside `storage_link_cables`.
- **Nothing changes in play:** datagen puts our two machines in the tag.
- **Tests:** `FabricatorCableGameTests.aBlockAPackAddsToTheReaderTagReadsTheRun` (new). The GameTest pack puts a smithing table in the tag. The cable draws an arm toward it, the run lists it as its only reader, and it reads the chest at the run's far end. The test also checks that our two machines read runs and a furnace does not. The cable class, with its arm test for our Fabricator, passes.
- **Faults (`tools/fault.py`, caught):** `StorageLinks.readsRuns` checking for our two machines again in place of the tag fails `aBlockAPackAddsToTheReaderTagReadsTheRun` ("the cable should draw an arm toward a pack's reader"). Checked with the other two branches merged in on top of main 522994021: fastTest green, and the asteroid, mining-laser and cable GameTest classes passed (34 tests).

## Decisions pending (for the owner)
- None.
