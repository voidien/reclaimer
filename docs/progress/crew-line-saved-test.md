## 2026-12-24: the black hole login tests allow a save of the crew (`crew-line-saved-test`)
- **Fixed, a test that could fail by chance:** `aVesselAnAddonSparesTakesNoOneAtLogin` failed in a full check. The player's line in the away ledger had ended at the login, and one tick later another ship's write saved every player and wrote them down aboard again, for a crash, as it should (`CrewAway.remember`). The test took that new line for the old one.
- It now asks for the line's end at the login itself, and three ticks later only for a line from before the login. `aBodyBackAboardAtLoginEndsItsLine` waits aboard a vessel in the same way and has the same check.
- Tests: the two named above; seen to fail with `tools/fault.py` (2 faults).
- Known issues: none. Nothing a player sees has changed.
