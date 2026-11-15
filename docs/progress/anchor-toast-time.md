## The Anchor's low-reserve toast says its time as the screen does (2026-11-15)
- The toast an Anchor's owner gets when the reserve falls low said its time left in seconds only ("about 1200 s of holding left") while the Anchor's screen says minutes and hours (a known issue from the notice toast, 2026-11-12). Both now say it by one rule, `AnchorRules.timeUnit` and `inUnit`: seconds under two minutes, then minutes, then hours, rounded down. The toast carries the time as its own line (`toast.void_reclaimer.station_anchor.seconds`, `.minutes`, `.hours`), so the client says it in its own language.
- Tests: unit `AnchorRulesTest.aTimeLeftIsSaidInSecondsThenMinutesThenHours` (the edges at 120 s and 7,200 s); GameTest `AnchorScreenGameTests.theAnchorsScreenShowsItsReserveAndItsOwnerIsWarned` reads the time the low toast says.
- Docs: `docs/design/ships-and-stations.md` (the A2 warnings).

## Known issues
- This replaces the known issue "The time left is in seconds only (\"about 119 s\"); the Anchor's screen says minutes."
