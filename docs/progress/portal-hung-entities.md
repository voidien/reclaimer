## 2026-12-21: Glue, item frames, armor stands and carts go through the portal with their ship (`portal-hung-entities`)
- A ship crosses the Atmospheric Portal as a copy of its blocks. Its super glue was deleted with the old ship, so a bearing or piston started again on Earth let go of what was only glued on; item frames, paintings, armor stands and minecarts were left floating in the level it came from.
- They are now picked up just before the old ship goes and set down in the new ship's plot, turned with the hull (`ship/AboardEntities`). Which ones: the types Sable keeps in a ship's plot (`#sable:retain_in_sub_level`), so a datapack can add to them, less contraptions (set down as blocks before the crossing) and seats. A cart keeps what it holds and who rides it, except players, who cross as crew.
- A ship that could not be assembled on the far side has them set down round its loose blocks.
- Fixes the known issue `portal-loses-hung-entities`.
- Tests: `ShipPortalGameTests.glueFramesAndStandsAboardCrossWithTheShip` (through a gate that lays the hull a quarter turn round). Faults: `faults/portal-hung-entities.txt`, with the ship.
- Not seen in a client: no words or drawing changed.
- Left: a jump or a tug moves the ship itself, so nothing aboard is lost there.
