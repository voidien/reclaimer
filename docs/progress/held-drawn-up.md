## Held bodies: the drawn up eases between ticks on the client (2026-12-13, `held-drawn-up`)
Found by the new camcheck case `asteroid-lap` (a Drone held on a gravity generator's rock, walked round it): the view's pitch went up in steps of 2 to 7°, one per tick, rather than frame by frame.

- **Cause:** `Holds.drawnUp` drew a held body's up from the up it stood along as its tick began (`Hold.boxUpBefore`) only when that was noted at the level's game time now. A client ticks its entities before its level's time moves on (`Minecraft.tick`: `tickEntities`, then `ClientLevel.tick`), so on the client the note was always a tick old and every frame was drawn at the up now: the view leant a whole tick at a time on a ball. The server's order is the other way round, which is why nothing server-side saw it.
- **Fix:** the note is taken by the body's own tick count (`Entity.tickCount`), which moves on in the same tick as the body's travel on either side; a body that crosses to another face of its frame takes the note with it.
- Tests: none that can see it: only a client ticks in that order, and a GameTest player is walked on the server. Seen to fail: in the test client, camcheck `asteroid-lap` as a Drone before the fix stepped once a tick, a turn of 5.6° past the camera's ease (run3-w233.txt; 13.5° in run1.txt), and after it eased frame by frame, 3.3° at one crossing (run4-w233.txt).
- Client look: ~/Projects/reclaimer-audit/solo-1213b/camera/run4-w233.txt (with the CSVs in reclaimer-w233's run/void_reclaimer/camcheck/20261213-231748).
- Left: one 3.3° hitch at an edge crossing, in L226 (narrowed).

## Decisions pending (for the owner)
- None.
