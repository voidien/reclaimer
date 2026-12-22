## 2026-12-22: A Mech undocked on a moving deck stays where it was left (`undock-mech-moving-deck`)
- A Drone that undocked from its Mech on a moving deck left the Mech at rest in the world, so the hold rule took it into the deck's frame at the deck's speed backwards and it slid. The Mech is now put back at the deck's speed there. The hold rule takes it a tick later, so it stands one tick of the deck's travel behind where it was left (0.22 blocks at 4.5 blocks a second), as a shell hopped out of does, and does not slide.
- `Docks.part` reads what ship held the two before it puts the frame back, and gives a frame that was not parked in their place that ship's speed (`Links.movesWithItsShip`, as a hop or a wake does). So does a parked frame (a Shuttle, a Titan) with no room to park, or one an addon's hold listener refuses. The escape pod's wreck still drifts on purpose.
- Tests: `DockingGameTests.aMechUndockedOnAMovingDeckStaysWhereItWasLeft`, on a deck drifting at 4.5 blocks a second. Seen to fail with `tools/fault.py`: without the speed it ends 0.71 blocks away, sliding.
- Not seen in a client: the test walks the player on the server.
- Found, not fixed: the player docking into the Mech on the moving deck slides (1.06 blocks in the test), and the Drone that undocked ended 0.70 blocks from where it undocked, held all along, probably pushed by the Mech standing a tick behind over it (vanilla's `pushEntities`; not proved).
- Left: the one tick behind is 3 blocks at 60 blocks a second and 10 at 200, with no sweep between, so in a cabin the Mech can end in or past the rear wall; `Holds.standOn` at once would end the lag and probably the push on the Drone (waits on the owner, n1221r-q-undock-mech-lag).
- Left: no test reads the speed of a parked frame (a Shuttle, a Titan) that is refused or does not fit on a moving deck.
- Left: two held to the world's blocks (a rock's field) while standing on a moving ship's deck: the Mech is still put back at rest and slides (in L76).
- Known issues: L76 keeps those two, the dock's yaw and pitch by teleport, the frame that does not fit or is refused, and a Titan's split half, which still slides.

## Decisions pending (for the owner)
- (n1221r-q-undock-mech-lag) A Mech undocked on a moving deck stands one tick of the deck's travel behind where it was left: 0.22 blocks at 4.5 blocks a second, 3 at 60, 10 at 200, with nothing checked between, and it probably shoves the Drone. Default taken: leave the lag, as a shell hopped out of has it. The other choice: stand it on the deck at once.
