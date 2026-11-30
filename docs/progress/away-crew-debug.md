## Black holes Phase 5: the LAN guests' ledger's debug writer (2026-11-29)
- **What changed:** the ledger's fifth PR (the design's `away-crew-debug`; `n1129k-wake-lan-guests`): `debug ledger crew_away [player] [clear]` in `debug/LedgerDebug`, beside the two ledgers it already wrote. A look in a client at the take at login needs a vessel lost while its player was away, which takes a second account; this writes the player's line as one logged out aboard a made-up vessel (`Debug vessel`) that the black hole nearest them (or spawn, within three regions) took, so their next login takes them as if aboard: the body lost, a Backup Core's wake, nothing to salvage. `clear` takes the line back first. `debug ledger` shows the line (the vessel, where, what took it) and whether the player is armed. Decided alone (a debug aid): Running page row `n1129l-da-debug-crew-away`.
  - `docs/debug-commands.md`: the row of `debug ledger`.
- **Tests:** `LedgerDebugTest.aCrewLineSaysItsVesselAndWhatTookIt` (the readout's words, lost or not, armed or not); `LedgerDebugGameTests.debugLedgerCrewAwayIsTakenAtTheNextLogin` (the line written lost aboard the made-up vessel, counted by the readout, kept through the logout, and the next login takes the player and ends it) and `debugLedgerCrewAwayClearTakesTheLineBack` (cleared, the next login takes no one). RESULTS
- **Fault checks (`tools/fault.py`):** FAULTS
- **Not seen in a client:** the command's lines are a gamemaster's debug text; the take it leads to is the death screen a black hole already gives.

## Decisions pending (for the owner)
- None (the row above is decided alone).
