## Black holes: rejoin-gravity-measured, the server's copy of a carried guest measured (2026-12-20, rejoin-gravity-measured)

- The known issue `rejoin-server-gravity-between-packets` now carries a measurement, read from rejoin-disarm's look 13 server trace (no new run): from the carry on, the server's copy has gravity 0.0 every tick and holds its height within 0.1 block for 60 s; the one tick of downward speed it brings into the carry is taken off by drag in about 10 s. The hold before the carry is still unmeasured, so the issue stays open, narrowed.
- Tests: none (docs only; the numbers are from `~/Projects/reclaimer-audit/solo-1218/rejoin-disarm/trace-server-13.txt`).
- Not seen in a client: no new look; the next look starts `carried-trace` at the login.
- Known issues: `rejoin-server-gravity-between-packets` narrowed, kept open.
