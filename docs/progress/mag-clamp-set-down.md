## 2026-12-21: A Mag Clamp set down in the world lets its vessel go (`mag-clamp-set-down`)

Found by reading the code in the known-issues sweep.

- A vessel set down in the world (a Station Anchor's station, Aeronautics' disassembly) copies its blocks' data. A Mag Clamp that was on and holding another vessel then stood in the world, still "Locked on." with no joint, waiting for a vessel it was no longer part of. Until it was turned off, the vessel it had held also still counted as held, so its own jump was refused.
- It now lets that vessel go as lost and says "The clamp must be built into a vessel or station.", as the Asteroid Tug has done since 2026-11-30 (`tug-set-down-lets-go`).
- A clamp aboard a vessel still waits for a held vessel that is not loaded.
- Docs: `docs/design/ships-and-stations.md`, the Mag Clamp.
- Test: `MagClampGameTests.aMagClampSetDownInTheWorldLetsItsShipGo`.
- A bug fix, so no row.

Not seen in a client: the line it says is the one a click on a clamp in the world already gives.
