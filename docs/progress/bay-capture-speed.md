## Repair Bay: a capture speed, so the bay is a dock and not a free brake

- Closes: n1218k-idea-bay-capture-speed
- A Repair Bay takes hold of the one vessel wholly inside only while it moves no faster than `repairBay.captureSpeed` blocks a second (new config, default 7: the owner's answer of 2026-12-19). A faster one keeps its speed and is not held until it slows; before, a vessel wholly inside was stopped dead from any speed, free and with no crash, and a fast one could end half outside, at rest and unheld.
- A vessel held already is held still and stays held; one let go stays let go however fast it leaves (it still counts as inside, so it is not forgotten and taken again when it slows); a fast one still makes a crowd (`BayHoldRules.judge(inside, letGo, tooFast)`, `slowEnough`).
- No new status: a bay with only a fast vessel inside reads `formed`. `debug bay` adds a line naming each vessel too fast to take, with its speed.
- Tests: `BayHoldRulesTest.aVesselTooFastIsNotTakenAndALetGoOneStaysLetGo`; `BayHoldGameTests.aDeckTooFastIsNotTakenUntilItSlows` (spot 1_546_000: at 10 blocks a second through a 48-long bay it is not taken and keeps its speed, `debug bay` names it; slowed to 3, it is taken and held still).
- Not seen in a client: the only new text is the config tooltip (from its comment) and a `debug bay` line.

- Review: a computer's `start()` on a vessel let go and still faster than the capture speed leaves it let go and answers `too_fast` (it had taken it off the let-go list, so it was neither held nor let go, and was stopped dead once it slowed inside). Tested in `aDeckTooFastIsNotTakenUntilItSlows`.

## Decisions pending (for the owner)
- (n1219b-da-capture-no-status) A bay with only a too-fast vessel inside reads `formed` (no new `too_fast` status for CC and the bay's screen); `debug bay` names it. Undo: a `too_fast` status, told on the screen and by `getStatus`.
- (n1219b-da-start-too-fast) A new answer of the Repair Bay's CC `start()`, `too_fast`, beside `pilot_thrusting`: a script can tell why the vessel stayed let go. The other way was to return the status (`formed`) and say nothing.
