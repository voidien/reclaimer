## Black holes: a guest standing on an orbit deck at logout, looked at on LAN (2026-12-13, rejoin-standing-guest)
Runs 6 and 7 of `rejoin-drift-recheck` lost a guest standing on the deck with thrusters on; this look asked whether a guest standing the normal way is lost too, before the multiplayer play test. A look only: no game code changed.
- The look: `mp.sh` dedicated server and the test client, `scene orbit hole aboard`, `debug thrusters off`, leave the Helm with BackSpace (as a player does), logout about 7 s later, back about 63 s later; `debug vessel`, `debug held`, `debug flight` and the entity's position read before the logout and 3, 12, 25, 45 and 65 s after the rejoin. Script and logs: `~/Projects/reclaimer-audit/solo-1212c/rejoin-standing-guest/` (`look.sh off|on`, `look1..3.log`).
- (A) thrusters off, standing: carried and safe. Held by the hold rule at logout and at every reading after the rejoin, on the same deck block, 0.0 blocks off the frame, alive at 65 s.
- (B) thrusters on 3 s before the logout: lost. Let go by the field (1.9 blocks off the deck), no vessel written down, no frame or kick at the rejoin, across the hole's edge 3.2 s after joining. New known issue `rejoin-hovering-guest-left`, with the code it points to and a play-test tip.
- Run 1 is left out: `/ride Dev dismount` from the server put the body off the deck (not held, no deck within 1.25 blocks), which a player leaving the Helm does not do.
- Client look: the LAN look above; no player text changes.

## Decisions pending (for the owner)
- (n1212c-da-rejoin-standing-guest) Case (B) is filed as a known issue and a play-test tip, not a strand bug: a body with thrusters on flies by design ("a flying body feels a field but isn't held"), and whether the carry should count a body flying in a ship's frame is a gameplay rule for the owner. The look left the Helm with BackSpace, not `/ride dismount`, which drops the body off the deck.
