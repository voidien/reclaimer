## Relics: a derelict satellite's locker no longer darkens a small wreck beside it (2026-12-17)

Known issue `derelict-locker-darkens-near-wreck`: `RelicBeacons.lockerOpened` matched any locker within 190 blocks of a relic region's spot, so opening the locker of a derelict satellite (swarm-derelicts) come down beside a coreless wreck put that wreck's beacon out though nobody had touched it.

- `RelicBeacons.lockerOpened(level, pos, table)`: a coreless wreck is cleared only by a locker holding one of its design's own tables (loot, prize or crawlspace cache), which is what `Relics.write` gives every locker it places; `RelicLockerBlockEntity.unpackLootTable` passes the table it unpacks. No saved data: the table is read before the unpack clears it, as the old "first look" check did.
- GameTest `RelicGameTests.aWreckGoesDarkWhenItsGivenUpItsCore` extended: a derelict's locker 20 blocks from a coreless wreck leaves it lit, the wreck's own locker puts it out; the fault (no table check) caught (`tools/ship.sh --faults`).
- Docs: `docs/design/relics.md` (the beacon paragraph).
- Left: a pack's derelict that reuses a wreck's own loot table would still clear that wreck, as before.

Tests: `RelicGameTests.aWreckGoesDarkWhenItsGivenUpItsCore` (extended).

Not seen in a client: no player text changed.

## Decisions pending
- None.
