## Tether and Backup Cores: a recall or a wake sets a tall body where it fits (2026-12-17)

Known issue `relief-when-boxed-2`: `Tether.freeSpotNear` sized every body as two blocks tall and never looked at the cell under the feet, so a Mech (2.16 tall) recalled to an anchor, or woken at a Backup Core, in a room three blocks tall was set 0.16 into the ceiling, and relief moved it a second later (up to 8 blocks in a corridor two blocks tall); a fence's top under the feet put any body half a block into it.

- `tether/Tether.freeSpotNear(level, pos, size)`: the first spot, in the same order (above, the sides, below), where the body's whole box, feet at the block's bottom middle, is clear of blocks (`noBlockCollision`, which reads the cell under the feet) and no cell it covers holds fire or a fluid but water; below sits as many blocks down as the body is tall. With none, the two-block spot as before, so no body is refused a spot it had. `freeSpotNear(level, pos, player)` sizes it by the player's standing box.
- Used by the recall teleport (`Tether`) and both Backup Core paths (`BackupCores.respawnAtSelectedCore`, `wakePlaces`).
- GameTest `TetherGameTests.aSpotFitsTheBodyThatWillStandThere`: a two-block body and a Mech under a ceiling three blocks up, a fence's top, and the fallback; both faults caught (`tools/ship.sh --faults`).
- Known issue `hatch-shut-in-mesh` deleted too: fixed by `hatch-open-clickable` (0918c495c), `SlidingHatchBlock.getShape` now always gives the panel (found in a triage; not seen in a client).
- Left: the Uplink Seat's home spot (`UplinkSeatBlockEntity.keepShip`) still takes the two-block spot: the body that comes home there is the one left in the seat, not the player's current box; sizing it would need the link's saved body size.

Tests: `TetherGameTests.aSpotFitsTheBodyThatWillStandThere` (new), `aFreeSpotIsNeverInFireOrLava` (unchanged).

Not seen in a client: no player text changed.

## Decisions pending
- None.
