## 2026-12-24: what moves aboard a docked ship leaves with it (`dock-chain-stops`)
- **Fixed:** a docked ship's piston that ran to its end and stopped, as a cargo door opened at a station does, left the blocks it had moved with the station when the ship was let go; so did a door opened for over a second and closed again, and a gantry on its way. A Docking Clamp knows a docked ship's blocks by their cells, and nothing told it when they moved. Now every contraption that sets its blocks down says where each went, and the clamp follows (`MovingParts.hasSetDown`, `DockingClampBlockEntity.setDown`).
- **Fixed by the same:** a shuttle docked to a freighter's own clamp, its piston out as the freighter docked to a station or was let go, left that load with the freighter or the station. Closes `dock-chain-piston-load`.
- The release no longer compares the whole station before and after: it could take blocks of the station's that the ship's own piston had pushed.
- Found by the review of a first, narrower fix.
- A piston names its own cell among the blocks it moves, and yet stays there: the clamp keeps it, and its head or pole as it comes out, so the whole piston leaves with its ship.
- Tests: `DockChainGameTests`, five new (the piston out at a dock and at a release, a door opened, one opened and closed, a gantry).
- Not seen in a client: nothing new to look at; the blocks are counted in the tests.
