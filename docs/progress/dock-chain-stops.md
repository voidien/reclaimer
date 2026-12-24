## 2026-12-24: a docked shuttle keeps what its piston pushed (`dock-chain-stops`)
- **Fixed:** a shuttle docked to a freighter's own Docking Clamp, with a piston or bearing running as the freighter docked to a station or was let go by one, left the blocks its piston had moved with the freighter or the station. The shuttle's machines now stop first and by themselves, and the clamp that holds it counts what they set down (`DockingClampBlockEntity.stopChained`). Closes `dock-chain-piston-load`.
- **Fixed beside it:** the freighter's clamp went on naming a cell the piston had left empty, moved along with the rest; a station's block that stood there would have left with the shuttle (`clampsMoved` forgets it).
- Tests: `DockChainGameTests.whatADockedShuttlesPistonPushedLeavesWithItOnceItsFreighterDocked` and `...IsLetGo`.
- Not seen in a client: nothing new to look at; the blocks are counted in the tests.
