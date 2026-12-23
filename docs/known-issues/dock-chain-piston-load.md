area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-23

A shuttle with a running piston or bearing, docked to a freighter's own Docking Clamp: when the freighter docks to a station or is let go by one, the moving blocks are set down first, a piston's where it had got to. The freighter's clamp names the shuttle's blocks by where they stood, so blocks set down elsewhere stay with the freighter when the shuttle is let go. The station's own clamp has no such gap: it counts what its station gained as the parts stopped (`DockingClampBlockEntity.release`). Found by reading (the review of `clamp-holds-on`), not seen in a game. A fix would stop the moving parts of each chained ship in turn and add what the ship gained to the clamp that holds it.
