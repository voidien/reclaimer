## 2026-12-23: a Lifter moved in the creative inventory keeps what its block holds (`lifter-creative-hand`)

- Known issue `lifter-creative-pack-item`: a client is never sent what a carried chest holds, and in creative mode the client says what each slot has, so moving a pack taken from a wreck emptied the chest in it.
- The server now remembers the loads a creative player's slots gave up (the last 8, until the player leaves) and gives the whole of one back to the pack that comes with its id (`body/lifter/LifterHand`, `mixin/CreativeLifterMixin` in `handleSetCreativeModeSlot`). Survival is untouched. A pack cloned with the middle button in creative mode carries a copy of the contents.
- Tests: `LifterGameTests.aPackMovedInTheCreativeInventoryKeepsItsChest` (two steps, said again, swapped, thrown out), through the real packet and its codec.
- Seen to fail: 3 of 3 faults (the load not remembered; the contents not given back; a pack that still lies in another slot not read). All 18 of `LifterGameTests` pass.
- Not seen in a client: the test sends what the creative screen sends.
- Known issues: none new.
