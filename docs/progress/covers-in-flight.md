## 2026-12-23: A wrench takes a cover off while you fly (`covers-in-flight`)
- While you fly, holding Shift and using a wrench on a Cover Frame takes its cover off, and on a Carved Block picks it up, as it does when you stand. Shift is the down thruster in flight, so the game never saw the sneak: a log only turned, and a stone cover did nothing.
- A Carved Block in a damaged save or schematic with no pieces at all is kept as saved. It stood as a block nobody could see or aim at, and a mirrored print of it could stop with an error.
- Both were found by an independent review of the covers and the carver; it found no way to double or lose a cover or a piece by hand, and two rare losses, now known issues.
- Tests: `CoverFrameGameTests.aFrameTakesABlocksLookAndGivesItBack`, `CarvedBlockGameTests.aCarvedBlocksItemHasItsPieces` and `.aGoneModsPiecesAreKeptAndAPrintPaysForWholeBlocks` (the wrench with the thrust-down key held and no sneak; a carving with no pieces).
- Seen to fail: `tools/fault.py`, 4 of 4 caught.
- Not seen in a client: the wrench in flight.
- Known issues: `carved-cover-contraption-occupied`, `carved-unread-lost-when-broken`.

Ideas for the owner:
- (n1222k-idea-wrench-sneak-in-flight) **A wrench counts as sneaking on every block while you fly with Shift.** As it is: a flying player can't pick up a Create block with the wrench, because Shift is the down thruster. Now only covers and carved blocks answer. (section: held)
