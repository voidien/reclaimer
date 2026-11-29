## debug held says when a body is on a ladder in its frame and whether it climbs it (a debug aid, decided alone, 2026-11-29)
- **What changed:** `debug held` gives one more line for a held body whose feet are in a ladder in its frame's coordinates (the block `Holds.climbing` reads: NeoForge's `isLadder`, so vines and scaffolding too): the block's id, where it is, its facing, and whether the body climbs it ("it climbs it", or "no climb: it lies flat on a floor or ceiling of its frame (up is east)" for a ladder facing along its frame's up, or a spectator's). Off a ladder there is no line, so the readout is as it was. Vanilla's own "on a ladder" looks at the world block where the body is drawn, never a ship's, so nothing said this before; it would have shown at once why a held mob stood at a ladder's foot (known issue L38) and shows which way a ladder must face on a turned deck.
- **Saved data:** none; read only, it changes nothing.
- **Where:** `space/hold/HoldReadout` (`ladder`).
- **Tests:** GameTest `DebugReadoutGameTests.debugHeldSaysWhetherABodyClimbsTheLadderAtItsFeet`: a pig held to the world's blocks at a ladder facing west climbs it held upright, does not with its up east (the ladder lies flat on a wall of that frame), and has no ladder line beside it.
- **Faults:** 3 of 3 caught: the line left out (none read upright), the climb's answer always no ("no climb" upright), and the block read a hair below the feet, not above (none read upright).
- **Decided alone:** row `n1129c-da-debug-held-ladder` (a debug aid, the standing yes for read-only debug commands and the decide-and-log trial).
- Not seen in a client: a debug command's chat lines, read in the GameTest.

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- None.
