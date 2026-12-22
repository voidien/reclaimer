## 2026-12-21: A docked vessel leaves with what its bearings and pistons move (`clamp-moving-parts`)
- A Docking Clamp remembered which blocks were the visitor's before the docking set down what its Create bearings, pistons and pulleys were moving. So those blocks joined the station unnoted, without a check for room, and stayed there when the vessel was let go.
- They are now set down first (`ship/MovingParts.setDown`), checked for room and remembered with the rest. A vessel that then has no room is refused as blocked, its parts at rest.
- A bearing or piston started again while docked is stopped as the vessel is let go, so its blocks are back in place and leave with it (`MovingParts.stopAt`). The clamp forgot docked cells that turned empty, as these do while the bearing turns, so their blocks stayed behind even when it had stopped by itself; it forgets none while a docked part moves (`MovingParts.anyRunning`; found by the test). What the station gains as the parts stop is counted as the vessel's, since a piston sets its blocks down where it had got to.
- Tests: `StationGameTests.whatADockedVesselsBearingTurnsLeavesWithIt` (docked turning, turned again while docked, let go). Faults: `faults/clamp-moving-parts.txt`.
- Not seen in a client: no words or drawing changed.
- Left: a station block that a docked vessel's bearing has taken hold of (by glue across the clamp) leaves with the vessel too.
- Left: the item frames and armor stands of a docking vessel were not looked at here.
