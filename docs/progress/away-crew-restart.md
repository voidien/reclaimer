## Black holes Phase 5: the LAN guests' ledger over a restart (2026-11-29)
- **What changed:** the ledger's fourth PR (the design's `away-crew-restart`; `n1129k-wake-lan-guests`): two restart pairs in `RestartGameTests`, tests only.
  - `aVesselLostWhileItsCrewWasAwayOutlivesARestart`: a player in deep space logs out, then their line is written marked lost (a made-up vessel, the black hole nearest spawn) before a clean stop; after the restart the line is still marked, by that black hole, and the player's first login takes them (dead of the black hole, the line gone).
  - `aGuestOnlineAtTheStopIsWrittenDown`: a body held in a vessel's frame far from every black hole is left online at a clean stop; after the restart its line names that vessel, not lost. It shows the guest written down either way, not the stop's own write (`CrewAway.onServerStopping`) alone: the logouts a stop makes (`PlayerList.removeAll`) write the same line on a test server, so a fault that takes the stop's write out is not caught (checked: every test passed with it in). The stop's write matters where no logout follows, which no test server makes.
  - Both are in `tools/restart-batch.txt` (their first halves end normally) and in the `restart` matrix of `.github/workflows/build.yml`. `BlackHoleAwayGameTests.farFromBlackHoles`, `platform` and `assemble` are package-private now, for the second pair.
- **Tests:** RESULTS
- **Fault checks (`tools/fault.py`):** FAULTS

## Decisions pending (for the owner)
- None.
