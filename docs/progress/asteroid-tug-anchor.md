## 2026-11-13: Asteroid tug, PR 3: a clamp anchors a towed rock as blocks, and the tug lets go (`TowedRocks`)

**Finished.** The owner's answers on the tug (2026-11-02): anchoring is the player's choice with a clamp, locked as blocks or left as a ship, and a rock is mined once it is anchored. This PR is the first of the two: locked as blocks.

- **A Docking Clamp docks a towed rock** as it docks any ship: the rock must touch its face, level and square to it within 10 degrees, and its blocks go into the clamp's station. Nothing in the clamp changed for that.
- **The tugs holding it let go by themselves** (`TowedRocks` hears `ShipDockedEvent` for a rock it lists): each reads `anchored` (new status, to the player and a computer) and posts `RockTowEvent.LetGo` (`isLost()` false). The rock's blocks are the station's now, so nothing keeps them from being mined.
- **Tests:** GameTest `AsteroidTugGameTests.aClampTakesATowedRockAndItsTugLetsGo` (a tug holds a rock against a station's clamp; the clamp docks 27 blocks, the tug reads `anchored`, the rock is no longer towed and the listener hears the let-go).
- **Fault checks (`tools/fault.py`, 2 of 2 caught):** the docked event not reaching the tug ("the tug once the rock was anchored: HOLDING, still holding"); the tug letting go without reading `anchored` ("...: HOLDING").

**Known issues.**
- A rock still held by a tug whose ship is turned more than 10 degrees from the station can't be docked as blocks, as any ship can't. Keeping a rock a ship at any angle is the next PR.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
