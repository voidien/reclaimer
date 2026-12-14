## Docs: the rejoin drift fixed on its parked branch (2026-12-13, rejoin-drift-parked-fix)
- The known issue `rejoin-carried-drift-out` names the fix on the parked branch `rejoin-drift-cause` (bad4b13d2, w211, pushed, verify passed, 4 faults caught): a pilot left in the Helm's chair by a lost seat is carried onto the chair's base, and a server teleport in a carried frame's coast keeps the frame's speed, with relief waiting while it coasts. Two LAN looks read 0.0 blocks off the frame from 3 s to 85 s, where main is flung 13 to 15 blocks. The branch stays parked until after the play test (protocol 8; reviewed before it lands); its 5 commits squash at landing. The issue file goes when it lands.
- Its two decisions taken alone are rows on the Running page (`n1213a-da-chair-guest-on-base`, `n1213a-da-coast-no-relief`) and bullets in the branch's own note.
- Left: the server's vanilla gravity on a carried guest (the idea below).

## Ideas for the owner
- (n1213a-idea-server-guest-gravity) **Stop the server running vanilla gravity and travel on a guest whose client flies it** (the rejoin-drift builder's idea): the server's copy of a carried guest's speed grows to -73 b/s, and at a tick's end it has the guest up to 3.7 blocks inside the deck; that set off the stuck relief in the rejoin drift, and the same wrong reading can hit any other server check made then (harm, speed checks, the recorder's facts). A change to how the server moves players: risky, so asked. (section: blackholes)

## Decisions pending (for the owner)
- None.
