## Docs: the rejoin drift fixed on its parked branch (2026-12-13, rejoin-drift-parked-fix)
- The known issue `rejoin-carried-drift-out` names the fix on the parked branch `rejoin-drift-cause` (bad4b13d2, w211, pushed, verify passed, 4 faults caught): a pilot left in the Helm's chair by a lost seat is carried onto the chair's base, and a server teleport in a carried frame's coast keeps the frame's speed, with relief waiting while it coasts. Two LAN looks read 0.0 blocks off the frame from 3 s to 85 s, where main is flung 13 to 15 blocks. The branch stays parked until after the play test (protocol 8; reviewed before it lands); its 5 commits squash at landing. The issue file goes when it lands.
- Its two defaults (a pilot left in the chair set on its base; relief waiting and teleports keeping the frame's speed in the coast) are questions on the Running page (`n1213a-q-chair-guest-on-base`, `n1213a-q-coast-no-relief`), gameplay rules, and bullets in the branch's own note.
- The branch's review (2026-12-13): no must-fix; five should-fix findings (a teleport out of the frame kept the hull's speed, the paced carry zeroing speed on a blocked axis, the design docs, the resend case, the protocol 8 landing lines) and four nits, being fixed on the branch.
- Left: the resend case and the server's vanilla gravity on a carried guest (the ideas below).

## Ideas for the owner
- (n1213a-idea-server-guest-gravity) **Stop the server running vanilla gravity and travel on a guest whose client flies it** (the rejoin-drift builder's idea): the server's copy of a carried guest's speed grows to -73 b/s, and at a tick's end it has the guest up to 3.7 blocks inside the deck; that set off the stuck relief in the rejoin drift, and the same wrong reading can hit any other server check made then (harm, speed checks, the recorder's facts). A change to how the server moves players: risky, so asked. (section: blackholes)
- (n1213a-idea-holdack) **`/vrclient holdack <ticks>`: hold this client's teleport ack** (the reviewer's idea), so vanilla's teleport resend comes in every look rather than by timing (1 of 7 looks); the rejoin drift's resend case could then be seen fixed. Client only, but it holds a network packet: asked, not under the standing yes. (section: debug)

## Decisions pending (for the owner)
- None.
