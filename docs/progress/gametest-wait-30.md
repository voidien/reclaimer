## gametest-wait-30: tools/gametest.sh waits thirty minutes for a suite's summary, not fifteen (2026-11-29)
Tools only. `tools/gametest.sh` polled for the summary 450 times two seconds apart (fifteen minutes), then went on as if the run had ended and killed the server ("the server did not exit within 60 s of the summary (killed)"). The main suite has grown to 1,875 tests and took 16 minutes on the T14 under a ship's verify (`crew-under-hull-floor`'s, 2026-11-29): the server was killed healthy, two tests from its summary, and the verify failed with no test red. The full CI's run of the same suite had taken 878 s that morning, already near the line.

- **`tools/gametest.sh`**: `polls=900`, thirty minutes; the server's own watchdog bound follows it (`-PgametestMaxSeconds`, polls × 2 + 300 s, 2,100 s now). A held run's three hours are unchanged.
- Not seen in a client: a tool's wait.

## Decided alone, yours to undo
- `t1129a-da-gametest-wait-30`: the GameTest wrapper's wait for a summary is thirty minutes (it was fifteen, which the main suite now passes on the T14), so a slow but healthy run is not killed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
