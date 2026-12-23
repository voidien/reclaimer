## 2026-12-23: what the first client look at the hull stack put right (`look-touches`)
- **A wreck's wall no longer looks like wallpaper.** The Old Hull Plate had one face, so its rust spot stood in the same corner of every block. It has four now, drawn in code (`tools/art/faces/make_faces.py`): plain on half the blocks, and worn, patched and rusty on a sixth each. The game picks one by where the block stands, so a wreck always looks the same. The item's picture stays, and wrecks already in a world get the new faces too.
- **The Plate Carver's wheel:** the stamp's place was blank until a block was copied, and read as a fault. It shows an empty outline now.
- Tests: `WreckPlateFacesTest` (four pictures, the rusty one a quarter at most, the item's picture kept).
- 2 of 2 faults on purpose were caught: the rusty face three times as common, and two faces with one picture.
- Client look: three wrecks and their locked rooms, from outside and inside: the faces mix and no row repeats. The carver's wheel shows the empty outline.
- Known issues: none.

Decisions pending (for the owner):
- n1222k-da-wreck-faces: how often each face shows. Default: plain three in six, the others one in six each. Decided alone, as art follows the settled style.
