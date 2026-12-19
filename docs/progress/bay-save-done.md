## Repair Bay: the let-go and done vessels saved with the block

- Closes: n1218k-idea-bay-save-done
- `station/RepairBayBlockEntity` saves the vessels it let go and those it repaired and let go (`bay_let_go`, `bay_done`: lists of Sable ids, left out when empty) and reads them back, so a repaired vessel still inside after a reload reads done and is not held again with nothing to do, and one let go by its flyer or a computer stays let go. The chunk is marked for saving when either set changes. An old save without the keys loads as before, with nothing let go.
- Fixes `bay-work-repaired-held-after-reload` (its known-issue file is deleted) and the reload half of `bay-hold-no-helm` (a vessel with none of our Helms, let go by a computer's `stop()`, stays let go over a reload; it still cannot be let go by thrust).
- Test: `BaySaveGameTests.aRepairedVesselStaysLetGoWhenTheBayLoadsAgain` (spot 1_547_000): a deck repaired and let go, the bay saved and a fresh one loaded from it in its place; the fresh bay reads it done and holds nothing.
- Not seen in a client: no text changed.
- Review: the bay keeps a saved id let go while Sable holds that vessel in a chunk not loaded yet (`notLoadedYet`), so a bay whose frame loads before the vessel's chunk does not forget it and take it again; and a copied bay (a schematic, its box dropped) reads no let-go or done ids. `aRepairedVesselStaysLetGoWhileSableHasItUnloaded` (its own batch, `bay_save_reload`) has Sable unload the vessel alone (`moveToUnloaded` to a far chunk), ticks the bay once in that same tick while Sable holds it, and checks the bay does not take it again once Sable has it back (Sable loads it back within five ticks, so the bay's own ticks may not catch it away). A real unload of the bay's chunk as well (`VesselReloads`) was tried first: in the GameTest the chunk came back newly made, the bay, its chest and its frame all air, with no save or load error in the log; not chased further, and a known issue (`docs/known-issues/gametest-reload-world-chunk.md`). So the bay's own mark of its chunk (`setChanged` when a hold is let go) is not tested by a real save.

## Decisions pending (for the owner)
- None.
