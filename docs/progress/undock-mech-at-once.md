## 2026-12-22: A Mech undocked on a moving deck stands where it was at once (`undock-mech-at-once`)
- A frame put back at an undock on a deck is held on that deck in the same tick, where the two stood (the owner's answer to row n1221r-q-undock-mech-lag). It was put back free at the deck's speed, and the hold rule took it a tick later, a tick of the deck's travel behind: 0.22 blocks at 4.5 blocks a second, 3 at 60, 10 at 200, past a small cabin's rear wall.
- The place is read from the ship as it is now, not from the player's place in the world, which is a tick behind the deck until the next tick. A climb already did both; the two share it now (`Links.standsAt`, `Links.standAsItWas`).
- A frame with no room to park, or one an addon's hold listener refuses, goes the same way: held if it fits, else set down clear of the hull at the ship's speed.
- Tests: `DockingGameTests.aMechUndockedOnAMovingDeckStaysWhereItWasLeft` now wants the Mech held at once and within 0.03 blocks of where the two stood; it allowed a tick of travel before.
- Seen to fail: 2 of 2 (the frame put back at the deck's speed and held a tick later; its place read from the player's place in the world). Docking, climbing and Uplink tests: 62 of 62. The Drone that undocks still ends 0.60 blocks from where it was (0.70 before), so the Mech's lag was not the main cause: L76.
- Not seen in a client: the test walks the player on the server.
- Left: no test of a frame refused or too big for its place on a tilted deck.
- Known issues: L76 loses the lag and the upright box in a tilted hull; the rest of it stays.
