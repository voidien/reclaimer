## Ships: the seated rejoin look on main after the landing (2026-12-13, rejoin-look-main)
- The seated rejoin LAN look (`~/Projects/reclaimer-audit/solo-1213b/rejoin-look/look-main.sh`, the dedicated server and the test client through `mp.sh`, from `rejoin-drift-cause`'s `look-seated.sh`) run on main a659a471f, after `rejoin-drift-land` and `dampener-frame-land`: thrusters on aboard the orbit-hole deck, logged out 45 s, back. The deck caught up 63.8 s away; the guest read 0.0, 0.0, 0.5, 0.6, 0.1, 0.0, 0.2 and 0.5 blocks off the deck's frame at 3, 10, 20, 30, 40, 55, 70 and 85 s, going 15.4 to 16.4 b/s with it (main before the fix: 13 to 15 blocks off from 10 s). Log: `look1.log` beside the script.
- Client look: the run above. No resend of the carry's teleport came in this run, so `docs/known-issues/rejoin-carried-drift-out.md` stays open on that case.
- Tests: none new (a look). Left: a look that forces a resend.

## Decisions pending (for the owner)
- None.
