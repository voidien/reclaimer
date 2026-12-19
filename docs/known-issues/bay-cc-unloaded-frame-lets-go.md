area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-19

While part of the bay's frame is not loaded, the hold ends with LetGo(LOST) (documented as the frame opening) and clears the let-go mark, so a vessel stop() let go is held again when the frame's chunk loads. (`bay-cc-unloaded-frame-lets-go`, 2026-12-19)
