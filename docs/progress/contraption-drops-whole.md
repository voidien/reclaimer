## 2026-12-23: a carved block or a covered frame a contraption can't set down drops whole (`contraption-drops-whole`)
- A Carved Block that rode a bearing, a piston or a gantry and stopped where an unbreakable block stands dropped with no pieces, as an item that can't be put down. It drops with its pieces now.
- A Cover Frame in the same place dropped bare and its cover was gone. Both drop now, and a cover of a mod that is gone stays on the frame's item.
- Create drops such a block with no block entity though it has the saved one at hand (`Contraption.addBlocksToWorld`). `mixin/CreateContraptionDropsMixin` hands it over for a block entity that asks for it (`hull/DropsWhole`, ours alone, no extension point).
- Create's own setting for dropping nothing there still holds. Nothing changes elsewhere: Create breaks any other block in the way to make room, so this is rare; the known issue made it sound common.
- Tests: `CarvedBlockGameTests.whatABearingHasNoRoomForDropsWhole` (a carved block, a covered frame, a frame whose cover's block is gone but not its item, a frame with a gone mod's cover).
- Seen to fail: 4 of 4 faults (the saved data not handed over; the cover not dropped; a readable item of a gone cover not dropped; what a gone mod left not read).
- Not seen in a client: no player text; the drops are read by the test.
- Known issues: `carved-cover-contraption-occupied` is fixed; other blocks that keep data on their item still drop as new ones there (`contraption-no-room-drops-bare`).
