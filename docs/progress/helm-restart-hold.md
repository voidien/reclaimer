## A ship saved under a script comes back held (2026-11-15, tests only)
- Closes the second half of a known issue of "CC item 2, PR C: the script's loss" (2026-11-11): "Not tested: ... the saved flag over a real restart (the plan asked for a restart test; the tag's write and read are tested in one run)." The first half, a pilot's hand ending the hold, is `loss-hold-pilot`'s.
- A new aero restart pair, `AeronauticsGameTests.aShipSavedUnderAScriptIsHeld` (X 385,000), run by `tools/restart-test.sh aero aShipSavedUnderAScriptIsHeld` and added to the Aeronautics job of `.github/workflows/build.yml` (so `tools/ci-local.sh` runs it too):
  - Before: the holds ship (`holdShip`'s blocks, now `holdHull`, a helper of their own), kept loaded by a ship ticket and with no pilot, is flown by a script with its dampener and RCS lock off, and the server stops and saves with the script still on it (its Helm saved holding).
  - After: the ship is back, its Helm with no script and holding as after a loss (`holdsAfterScriptLoss`, Lua's `isHoldingAfterScriptLoss`, the goggles' script state 2). Shoved at 2 blocks a second and spun, it is stopped by the Helm alone within 120 ticks, the ships' cloud drag off.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`, restart runs): the Helm reading its saved flag as not holding ("saved under a script, the Helm came back with script null, holding after a loss false"), and the Helm saving the flag only after a loss, not while a script flies it (the Before half: "a Helm under a script, set to hold, is saved as {parked:0b}").
- Docs: `docs/design/ships-and-stations.md`, CC item 2's loss setting ("So is one flag, that a script was flying..."), names it.
- No game code changed. A restart test: the full CI is due straight after this merge (CLAUDE.md, workflow rule 8).

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
