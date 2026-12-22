## 2026-12-22: A Mech undocked on a moving deck stays where it was left (`undock-mech-moving-deck`)
- A Drone that undocked from its Mech on a moving deck left the Mech at rest in the world, so the hold rule took it into the deck's frame at the deck's speed backwards and it slid. The Mech is now put back at the deck's speed there and stands where it was left.
- `Docks.part` reads what ship held the two before it puts the frame back, and gives a frame that was not parked in their place that ship's speed (`Links.movesWithItsShip`, as a hop or a wake does). So does a parked frame (a Shuttle, a Titan) with no room to park, or one an addon's hold listener refuses. The escape pod's wreck still drifts on purpose.
- Tests: `DockingGameTests.aMechUndockedOnAMovingDeckStaysWhereItWasLeft`, on a deck drifting at 4.5 blocks a second. FAULTS_RESULT
- Not seen in a client.
- Known issues: L76 keeps the dock's yaw and pitch by teleport, the frame that does not fit or is refused, and a Titan's split half, which still slides.
