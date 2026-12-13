## Ships: an open Iris or Sliding Hatch can be clicked shut (2026-12-13, hatch-open-clickable)
Found by the owner in the play test: the base scene vessel's Iris Hatch "completely disappeared when opened" and could not be shut.
- Cause: an open segment's outline shape (`getShape`) was empty. The game's look ray reads the outline first and only then the interaction shape, so with nothing to hit, the hand never reached `useWithoutItem`. The Sliding Hatch had the same fault.
- Now `IrisHatchBlock` and `SlidingHatchBlock` always keep the panel as their outline, and only their collision shape (`getCollisionShape`) is empty while open. Sable builds a ship's physics voxels and entity collision from the collision shape (`VoxelNeighborhoodState`, `SubLevelEntityCollision`, read with `javap`), so ships, bodies and shuttles still pass through an open door. An open hatch now shows its block outline when looked at, and Sable's entity shadows may fall on it (its shadow renderer reads the outline).
- Workaround for the play-test pack built before this fix: a lever on a hull block touching the hatch (on opens it, off shuts it).
- Design doc: `docs/design/ships-and-stations.md`, after the Iris Hatch line.
- Tests: `HullGameTests`, the Sliding Hatch door and the 16 x 16 iris: once open, each block still lets a ship through (collision empty, as before), and now a look along its axis from either side hits it (`ClipContext.Block.OUTLINE`, as the game's pick does).
- Seen to fail: `tools/fault.py` with `~/Projects/reclaimer-audit/solo-1213a/hatch-open-clickable/faults.txt` (the old empty outline put back on each).
- Not seen in a client: the next pack carries it; the owner's play test found it.
- Ref: `hatch-open-clickable`.

## Decisions pending (for the owner)
- None.
