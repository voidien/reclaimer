## 2026-12-24: a passenger on Earth is not shoved by the ship's first tick (`new-ship-first-tick`)
- **Found in the two-player run 11 of 2026-12-24:** just through the portal, a client has only one pose of the arrived ship and read its speed from the pose it was sent with: 23 blocks a second for a ship doing 5. The passenger floated over the deck, and the frame's speed limit pulled them along at 13 in one tick; they came to rest 3 blocks down the deck, unhurt.
- Now a client believes no last pose of a ship it got within the last 10 ticks (`ShipMotion.FRESH_TICKS`): such a ship has no speed until it has been seen twice, a tick later. A ship it has had for longer, and every ship on the server, reads as before.
- Tests: `ShipMotionTest.aShipJustSentHasNoSpeedUntilItIsSeenToMove`, `aShipHadForAWhileGoesByItsLastTick`. Faults (`tools/fault.py`): 2 of 2 caught.
- Not fixed here: known issue `earth-passenger-starts-at-rest`.
Client look: seen with two real clients on the test server, 2026-12-24 (run 12): 11 rounds through the portal and back, one askew, each with a quit and three with a killed server; the passenger moved 1.1 blocks on the deck at most, 0 misses.
