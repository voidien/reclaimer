## 2026-12-24: `debug vessels` lists a block with another ship's number (`vessels-mismatch`)
- The owner's answer: Build it (row n1224a-idea-vessels-mismatch). It only reads.
- Below the register, `debug vessels` lists each loaded Helm or Registry Plate that carries another number than its ship's, with its place and both numbers. Right for up to a second after a dock, a break or a new block; one that stays is a fault.
- Not listed: a block a clamp or a hangar pad holds, one that is just leaving, and one on a station, which keep their own number on purpose.
- Tests: `ShipRegistryGameTests.theVesselListNamesAPlateWithAnotherShipsNumber`, and the docked vessel in `RegistryPlateGameTests.aVesselWhoseClampIsBrokenKeepsItsNumber`.
- Seen to fail with `tools/fault.py` (3 faults).
- Client look: none needed (a command's text).
