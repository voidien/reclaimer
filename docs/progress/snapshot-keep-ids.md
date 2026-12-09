## Debug: a snapshot restore keeps an unchanged vessel's id (2026-12-09, snapshot-keep-ids)

- From n1209h-idea-snapshot-keep-ids (the owner, "Build it", 2026-12-09).
- `debug/WorldSnapshot`: a snapshot now keeps each vessel's id (file version 2; a version 1 file still reads, its vessels with no id). A restore keeps each saved vessel still in the level, anywhere in it, whose blocks (block entities whole) are as saved: it is not taken away but stopped, moved back and turned as it was, and given its saved speeds two ticks later (Sable's teleport keeps a vessel's speed, and a speed given in a teleport's tick is lost), so its id and what is kept by it (a clamp's hold, a link, a held body's frame, `debug sweep` history) stay. Any other vessel in the cube is taken away and the rest come back new, as before; with none taken away the restore runs at once. `Restored` counts the kept ones, and the command says how many kept their ids.
- Fixed on the way: two restores of different spots at once in one dimension took each other's place in `SceneArrival` (one key per dimension), so the first never finished; the key now names the spot too. Seen when the new test ran beside the old one.
- Tests: `WorldSnapshotTest.aVesselsIdIsSavedAndAnOldFileHasNone` (unit); `WorldSnapshotGameTests.aVesselUnchangedSinceTheSnapshotKeepsItsId`: of two saved vessels, one drifts out of the cube (seen moving first) and comes back to its corner with its id, stopped, and one with a block changed is taken away and comes back new; nothing else kept or taken.
- Docs: `docs/debug-commands.md` (the snapshot row).
- Not seen in a client: one more count in a debug command's line.
- Seen to fail (`tools/fault.py`): 7 of 8 faults caught (the per-spot key, the unchanged check off and always on, the kept vessel not moved back, not stopped first, the id not saved, the id not kept); one, the speeds always set, proved nothing on its own and became the stop-first fault.
- Known issues: none.

## Decisions pending
- n1209m-da-snapshot-keep-ids-match: a vessel is kept only when its blocks, with their block entities, match the saved ones exactly (a Create block whose data changes as it runs makes it come back new, as before); a kept vessel stays still for two ticks before its saved speeds; and it is looked for anywhere in the level, not only in the cube.
- The snapshot file format went to version 2 (an id per vessel); version 1 files still read. A debug file, no save.
