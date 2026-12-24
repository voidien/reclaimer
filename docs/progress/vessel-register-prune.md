## 2026-12-24: the ship register forgets unnamed ships that are gone (`vessel-register-prune`)
- **Fixed:** each unnamed ship with neither Helm nor plate that a Docking Clamp let go left an id in the register's `unnamed_before` for good, so an automated dock running for weeks grew the saved file. A server's start now drops those no level has any more (`ShipRegistry.forgetGone`).
- The numbered entries all stay, on purpose: a ship set down as plain blocks is in no level's list, and its Helm still carries the number its name and log are kept under. One row is written for each ship ever given a Helm or a plate.
- Closes `vessel-register-only-grows`.
- Tests: `VesselRegisterTest.theUnnamedThatAreGoneAreForgottenAndNoEntryIs`, `ShipRegistryGameTests.aLaterStartForgetsTheUnnamedThatAreGone`.
- Not seen in a client: nothing to see.
