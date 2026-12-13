## Debug tools: `debug ledger crew_away why` says what a logout now would write (2026-12-13, debug-away-why)
The carry builder's and its review's idea (`n1213a-idea-debug-away`), built under the standing yes for read-only debug commands, so the play test's pack has it.
- `/void_reclaimer debug ledger crew_away why [player]` (`debug/LedgerDebug`, `CrewAway.logoutNow`): read-only. Line one, the verdict (`CrewAway.logoutVerdict`, pure): written down aboard a vessel by the edge's rule (seated, standing, tracked or held); written down hovering in a ship's frame so many blocks off its box, within the margin (`carry-hovering-guest`); or no vessel and why (not in deep space, no ship's frame, past the margin, held to something else). Then a saved hold's vessel the line is kept for, the line the ledger holds now and whether they are armed; for a hovering guest, that a rejoin while the vessel stays loaded drops the line (known issue `rejoin-hovering-guest-left`).
- Stacked on `carry-hovering-guest` (it reads `aboardAtLogout`'s parts).
- Tests: unit `CrewAwayTest.theLogoutVerdictSaysAboardHoveringOrWhyNot`; GameTest `BlackHoleCatchUpGameTests.aGuestHoveringInADecksFrameAtLogoutIsCarriedAtTheRejoinAndOneFurtherOffIsNot` now reads the verdict for its three guests before the logout (hovering, past the margin, no frame).
- Seen to fail: `tools/fault.py` with `~/Projects/reclaimer-audit/solo-1213a/debug-away-why/faults.txt` (a hold elsewhere ignored; the frame's ship never found).
- Listed in `docs/debug-commands.md` (the `debug ledger` row).
- Not seen in a client: chat text from a debug command; the play test may use it.
- Closes: n1213a-idea-debug-away
- Ref: `debug-away-why`.

## Decisions pending (for the owner)
- (n1213a-da-debug-away-why) Built at once under the standing yes, as a `why` under `debug ledger crew_away` rather than a new `debug away`, so it sits beside the ledger it reads. Undo: a separate `debug away` command, or take it out.
