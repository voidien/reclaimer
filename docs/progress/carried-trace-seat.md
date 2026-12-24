## Debug: carried-trace-seat, the tick trace starts when you get up from a seat (2026-12-23)
- The owner's Build it on `n1223e-idea-carried-trace`: with `/vrclient carriedtrace on` (or `-Dvoid_reclaimer.record=true`, on both sides) the `[carried-trace]` lines also start as a body gets up from a Helm or another seat aboard, not only after a carry near a black hole. A line says so. Read only.
- Test: `CarriedTraceLoginTest.whoGetsUpFromASeatAboardIsTracedWhileSwitchedOn`.
- Known issues: none. Not seen in a client: log lines only.
