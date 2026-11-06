## Fix: breaking a docked Docking Clamp lets its ship go
- The full mod review (2026-11-06) found that `DockingClampBlock` had no `onRemove`: a clamp broken while it held a ship, by hand or by a crash (the clamp isn't crash-proof), took its list of the visitor's blocks with it, and the visitor stayed fused into the station for good, with nothing left to let it go.
- `DockingClampBlock.onRemove` (not when moved by a piston or swapped for its own block) calls `DockingClampBlockEntity.releaseAsItGoes`, which lets the ship go on the next server tick (a `TickTask`), so no ship is made in the middle of whatever broke the clamp. The release itself is the same as `release()`, now a static method both share: the visitor gets its name and data back and its pilot keeps the chair.
- Test (aero suite): `StationGameTests.breakingAClampLetsItsShipGo`: dock a named ship, break the clamp, and the ship is its own again by its name. Fault check: with `DockingClampBlock.onRemove` not calling `releaseAsItGoes`, it fails with "breaking the clamp left its ship part of the station". `aPilotStaysInTheChair` still passes on the shared release.

## Decisions pending (for the owner)
- **Should the Docking Clamp be crash-proof** (in `#void_reclaimer:crash_proof`)? Left as it was (not), since a broken clamp now lets its ship go. It is on the decisions page with the station hearts.
