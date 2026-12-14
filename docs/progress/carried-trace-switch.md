## Debug: `/vrclient carriedtrace` (2026-12-14, `carried-trace-switch`)
The owner's Build it on `n1213a-idea-coast-trace`, a per-tick coast trace for a carried guest. Most of it was there already (`debug/CarriedTrace`, rejoin-drift-cause): a client `C` line a tick for 1200 ticks after a carry with the body's offset from the hull's middle (`rel`), the frame, the pull it fell by and the coast ticks left, and `/vrclient record bundle` already takes `logs/latest.log` whole. What was missing, and is built: switching it on in a normal game (`/vrclient carriedtrace on|off`, the client's lines; it took `-Dvoid_reclaimer.record=true` alone) and a short summary (`debug/CarriedTraceSummary`): bare `/vrclient carriedtrace` and a last `[carried-trace] summary` log line give the ticks, the ticks that coasted, the offset from the hull's middle first and last, the most it strayed while coasting and after, and the top frame speed. The summary is not in `debug flight`: that is a server command, and the client's trace would need a payload to reach it.

- Tests: `CarriedTraceSummaryTest` (the coast's drift against the after's, ticks with no ship). Seen to fail with `tools/fault.py`.
- Not seen in a client: a carry needs an orbit catch-up of a guest aboard (`mp.sh`); the command's switch and summary are client-only text, unit-tested.

## Decisions pending (for the owner)
- (n1213c-da-carried-trace-switch) `/vrclient carriedtrace on` switches only the client's lines on (the server's still need `-D`), and the summary lives in the client command, not in the server's `debug flight`.
