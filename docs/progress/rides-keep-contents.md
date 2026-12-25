## 2026-12-25: what ship decor holds survives a Create contraption (`rides-keep-contents`)

- A Crew Locker, a Medicine Cabinet, a Cargo Crate, a Wall Shelf, Tool Hooks, a Table and a Suit Rack that ride a Create contraption (a bearing, a piston, a gantry) and stop at a block that can't be broken, as bedrock, drop with all they held. Create dropped the block alone there, and the items were gone. They ask for it by `hull/DropsWhole`, as a Carved Block and a Cover Frame do; Create carries none of their items as storage, so nothing falls twice.
- A Suit Rack set down by a contraption where there is room was gone, its set with it: Create asks each block just before it stands whether its neighbours let it, and the first half has no other half yet. A half that does not stand yet is now looked at a tick later, and only one left alone then breaks and drops its set. Its two halves also ride together, glued or not, as a door's do (`machine/MachineSetup`). The test over every piece found it (2026-12-25).
- The others set down where there is room already kept everything; the test now says so for each.
- Client look: none needed, nothing a player sees changes.
- Tests: `StowageGameTests.onAContraptionEachKeepsWhatItHoldsAndDropsItWhereThereIsNoRoom`, each piece with room and with none. Seen to fail: 7 of 7 faults caught (`tools/fault.py`).
- Old wording: none.
