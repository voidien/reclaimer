## 2026-12-25: an opening hatch is lit by the sky before any ship is in sight (`hatch-sky-light`)
- **The fault:** in a world where no ship had been drawn yet, the moving or half-open panel of a Sliding Hatch or Blast Door was nearly black in open space, beside a well lit frame. A machine's turning shaft uses the same kind of drawing.
- **The cause:** Sable adds a number of its own, `SableSkyLightScale`, to the shaders of the chunk render types and sets it only as it draws ships (back to 1 after the last). Until the first ship it is 0, and what a block entity's renderer draws with such a shader loses its sky light. Measured: the client's sky light beside the hatch is 15, a sign, a pot and a banner beside it are lit right.
- **The fix:** `client/render/ShipSkyLight` sets it to 1 at each frame's start, in every one of those shaders. Sable still sets each ship's own share. No file of Sable's is touched; a Sable without the number is passed over.
- Tests: `ShipSkyLightTest`. Seen to fail (`tools/fault.py`): 3 of 3 (the number set to 0, a shader not loaded yet asked for its number, the check for the number turned round).
Client look: 2026-12-25, a new world with no ship: a Sliding Hatch in a frame, one in the open and a Blast Door, all part open, are as bright as the hull plates beside them, as placed and after a reload of the chunks. Before the fix the same panels were nearly black.
- Looks changed: assembly
- Not by this change: the Drone's gyroscope rings turn all the time in that view, so the picture shows them wherever they were as it was shot. The same code shot on its own gives a third pose, the lighting the same in all of them. `look-idle-still` holds the idle for the whole look check.
- Known issues: none.
- Ref: found on the look at the Hangar Door (`hangar-door`), the owner's answer n1225d-fold.
