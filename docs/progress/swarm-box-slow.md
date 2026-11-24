## The Swarm's box shows only under 3 blocks a second (2026-11-24, swarm-box-slow)
**Asked by:** the owner, Running page row `n1124c-swarm-box-in-flight` (answered 2026-11-24: the box shows only under 3 blocks a second).

**Why:** with the Swarm fitted, a block in the pack and an empty hand, the white box 4.5 blocks ahead was drawn all the time: it rode in the middle of the screen for a 1,150-block flight and crossed the echo's words.

**Changed:**
- New `client/input/SwarmBox.shown(speed, onFace, aboard)`: in open space the box is drawn under 3 blocks a second (`MAX_SPEED`, a constant: the owner's number). On a block's face (Sneak held) and aboard a ship it is always drawn; a ship's own speed is in the body's.
- `ClientNaniteController.onRenderStage` asks it. The click is not changed: it builds at any speed.
- `docs/design/replicator-and-tools.md` says it.

**Tests:** `SwarmBoxTest` (shown at rest and at 2.9, not at 3 or 10; always on a face and aboard).

**Fault checks:** 1 of 1 caught. What the tests said with the faults in: SwarmBoxTest.theBoxInOpenSpaceShowsOnlyWhenSlow(): at 3 blocks a second ==> expected: <false> but was: <true> 

**Client look:** owed; it is done on `main` after the merge, with the other replay fixes, and written in a later note.

**Known issues:** none new.

- Closes: n1124c-swarm-box-in-flight
