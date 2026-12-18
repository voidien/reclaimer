## Debug tools: /vrclient hatches, where the Sliding Hatch panels near you are drawn (2026-12-18, vrclient-hatches)

- **`/vrclient hatches`** (`client/debug/HatchCheck`, registered in `ClientResetEvents`): the Sliding Hatches within 64 blocks of your eyes, in the world's chunks and the loaded ships', counted by where their panel is drawn (`hull/HatchMesh`, the hatch-shut-in-mesh hand-off): in the chunk mesh (with how many frames ago a build read the newest in), going into it, held for a mesh without it, or drawn by the renderer. Then, nearest first and at most 12, each one out of the mesh with its position, distance and the frames since a mesh build read its hand-off (or that none has), or the ticks it has been held (at most 10). In chat and in the log (`[hatches]`). Read only: no state, save or packet changes.
- `HatchMesh.framesSinceBuilt(frame)`: a read-only accessor for the readout (the frames since a build read the present hand-off, -1 if none).
- Listed in `docs/debug-commands.md`; the backlog line left `docs/debug-tools-backlog.md`.

Tests: `HatchCheckTest` (new, 5 tests) and `HatchMeshTest.framesSinceBuiltCountsOnlyABuildOfThePresentHandOff` (new). Faults caught: 7 of 7 (`tools/fault.py`): going in counted as in the mesh, held counted as the renderer's, not nearest first, no cap on the list, a hatch no build read said as built, the newest in the mesh taken from the last listed, an older hand-off's build counted.
Not seen in a client: a read-only readout.
Closes: n1201f-hatch-mesh-readout
Left: nothing.

## Decisions pending (for the owner)
- (n1218h-da-hatches-layout) Decided alone, a tool's layout: 64 blocks around the eyes (as `/vrclient pins`), only the hatches out of the mesh listed one by one, at most 12, the ones in the mesh only counted; yours to undo.
