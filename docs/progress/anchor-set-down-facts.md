## Tests: the set-down Anchor test names when the copy last ticked (2026-12-08, anchor-set-down-facts)

- `AnchorHoldGameTests.aHeldStationSetDownLetsGoOnce` failed once (known issue anchor-set-down-holds): the Anchor set down in the world still held its old station 20 ticks on. Its failure line now also gives the copy's `StationAnchorBlockEntity.setDownFacts`: the game tick it loaded and last ticked at against the game time, whether its old block's let-go is still on record (`AnchorHold.letGoSaid`), and whether it waits for its station. A repeat then says which it was: a copy that never ticked (record still kept, last tick before the set-down or none) or a let-go that was never recorded (no record, copy waiting out its grace). The Anchor keeps the game tick of its last server tick (`tickedAt`, not saved) for it.
- What reading shows (Sable 2.0.6, `javap`): `SubLevelAssemblyHelper.moveBlocks` calls `removeBlockEntity` on an old place before clearing it only for blocks in Sable's tag `sable:silent_assembly_removal`, which does not hold the Station Anchor, and clears old places with `LevelChunk.setBlockState`, which calls `StationAnchorBlock.onRemove` with the old block entity still there. So the original's let-go always goes through `letGoRemoved`, which records it, and the `letGoTaken` path the known issue suspected is ruled out for a set-down; a copy that did not tick is what is left.
- Known issue anchor-set-down-holds stays open (its file is on the stretch's fold branch, updated with this).
- Decided alone (test aid): row n1208i-da-anchor-set-down-facts.
- Seen to fail: not applicable; no new assertion, only a longer failure line.

## Decisions pending (for the owner)
- None.
