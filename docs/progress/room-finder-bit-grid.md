## 2026-12-26: the room finder marks its blocks in a bit grid (`room-finder-bit-grid`)
The owner's "Build it" on `q-kzv9b`. A look for a closed room (`AirlockRoom.around`) costs under half of what it did. Nothing changes in play: the same rooms, ways out and their order, cap and tags.
- `hull/RoomWalk`, new and pure, is the walk. Where it has been is a bit of a 16-block section, and a section is made when the walk first comes to it, so a corridor of 4,096 blocks is right and stays small. The hash sets are gone from the walk (sorting and joining the doors after it still uses them; that is a handful of blocks).
- **The bits alone gave about 1.4 times.** The rest was in reading the level, so a look now asks for a chunk (and whether it is loaded) only when it comes into another one, asks what the tags say of a state once, and works out a block's shape once instead of twice.
- **Cost, old and new by turns in one server, medians in ms once warm** (throwaway bench, not kept): a room of 200 blocks 0.044 to 0.017, one of 4,096 0.67 to 0.26, open space to the cap 0.45 to 0.21.
- **The kept bench, `aLookForAClosedRoomBench`, three runs each, means of 200 in ms:**
  - 200 blocks: before 0.046, 0.061, 0.145; after 0.022, 0.035, 0.021.
  - 4,096 blocks: before 0.808, 0.920, 0.695; after 0.310, 0.395, 0.788 (the last holds one look of 96.5 ms; 0.31 without it).
  - Open space: before 0.413, 0.593, 0.600; after 0.222, 0.260, 0.210.
- **The first look is slower:** the first at 4,096 blocks took 0.8 to 1.3 ms before and 3.3 to 3.6 ms after; the first of all, at 200 blocks, 2.9 to 3.2 ms before and 3.4 to 6.3 ms after. Likely Java running new code before it has compiled it, where the hash sets are warm from the rest of the game; not looked into.
- Single looks of 12 to 97 ms turn up in both sets of runs (27, 34, 12 and 28 ms before, 97 ms after). Cause not looked for.
- Tests: unit `RoomWalkTest` keeps the walk as it was and compares each block read, its order, the ways out and the end: 4,000 seeded rooms (doors, half shapes, holes, section corners, negative places, the edge of what is loaded, the cap at the room's size and one under), corridors of one under, at and one over the cap along each axis, a cube of 4,096. GameTest `RoomSealGameTests.aLookReadsEveryChunkOfARoomAndLoadsNone`, new. The Airlock, RoomSeal, Window and Tube GameTests and the panel's peripheral test pass (20). In the throwaway, old and new also gave the same `Found` on 9,000 looks in 1,500 random rooms of real blocks, with all our doors, at both ends of the build height and at the edge of what is loaded.
- Seen to fail: 5 of 5 unit faults and 4 of 4 game faults (`tools/fault.py`).
- For room air PR 2: a finished `RoomWalk` holds the room's blocks in order, their number and the bits; nothing reads them yet, and a way out is marked in the bits too.
- Not seen in a client: nothing visible changed.

## Ideas for the owner
- (n1226-bench-median) **Benches print the median beside the mean.** One pause of 96 ms made a mean of 0.31 ms read 0.79, so a bench needs several runs and a hand calculation; `TickCostBench.time` could give the median too, and one run would do. (section: debug)
