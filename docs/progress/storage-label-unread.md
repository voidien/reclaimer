## 2026-12-22: A Storage Label whose filter can't be read takes nothing (`storage-label-unread`)
- From the review of the plate. A label whose saved filter can't be read (its mod is gone) looked blank, so marked as an overflow it would have taken everything, and plain it would have left its container open to anything. It counts as a label that matches nothing now (`StorageLabelBlockEntity.filterUnread`), until a filter is set or the mod is back.
- A plain item with a gone mod's data on it was only ever a ghost: the label keeps it, to stay unread, and the plate's own item no longer carries it.
- A filter set or cleared since lets go of such a ghost. A filter item it can't read stays, and `clearFilter()` answers false while there is one, as the label would not be blank after.
- Picked up with a sneaking wrench, or broken, the plate leaves a real filter at rest where it was. Create's own drop is tossed, and in zero-G it drifted off.
- Tests: `CCStorageLabelGameTests.aComputerClearsAGhostItCantReadAndNotAFilter`, `StorageLabelSortingGameTests.aLabelThatCantReadItsFilterTakesNothing`, `StorageLabelGameTests.aSneakingWrenchPicksTheLabelUpAndLeavesItsFilterAtRest`, `aContraptionCarriesALabelAndItsFilter` (a real bearing takes a labelled chest up and sets it down turned) and one more step in `aLabelKeepsItsFilterAndOverflowThroughAReload`.
- Seen to fail: 8 faults (an unread label read as blank or as matching, a ghost on the plate's item or kept after a clear, a clear that leaves a kept filter, the filter tossed or dropped twice, a turn).
- Not seen in a client: no words or drawing changed.
- Left: nothing on the plate tells a player that its filter can't be read; it looks blank and takes nothing (`storage-label-feedback` can say it).
