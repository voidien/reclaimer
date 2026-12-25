## 2026-12-25: a face that would be black shows before a client is started (`face-light`)
- **`tools/face_light.sh [NAME]`** (the owner's Build it on `q-9q3tv`): draws the shapes our code makes with Sodium's own rule for light, with no client, and names each side that would be dark or that faces another way than its corners go round. The rule is the one behind the domes' black ribs of 12-25: an outcome of 256 kept in one byte is 0.
- **`FaceLightTest`** checks all of them in every unit run: every hull shape and window in its eight turns, the domes 3 to 15 wide rising each of the six ways, every tube piece in all its turns.
- Not covered: models from files (their slants are 22.5 or 45 degrees, whose rounded normals stay under the limit) and what a renderer draws (doors, engine bells), which Sodium does not light this way.
- Tests: `FaceLightTest`, seen to fail with `WindowSides.packed` rounding to the nearest and with a dome's way turned round.
- Not seen in a client: a test and a tool, nothing in the game changes.
