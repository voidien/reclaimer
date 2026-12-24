## 2026-12-24: a passenger resting on a steered ship keeps their place (`deck-rest-place`)
- **Found in the two-player survival run:** on a long flight, with the pilot correcting the course about once a second, a passenger resting on the deck crept outward by about 0.2 blocks a second and in the end off the stern (3.2 to 17 blocks from the chair in 72 seconds). Flying straight, or one steady turn, moved them 0.3 blocks at most.
- Why: the speed a passenger is carried at is the ship's over the last second. On a ship that turns, a speed read a little late points a little outward, every time, and nothing gave the place back.
- `flight/DeckRest` moves a resting body back to its place on the hull, by at most half a block a second. It costs no energy, and a thrust key ends it at once. A hard spin throws a passenger off as before.
- Tests: `DeckRestTest` (the pure rules; the measured creep stays under half a block) and `DeckRestGameTests.aRestingPassengerKeepsTheirPlaceOnASteeredShip`.
- The place is the middle of the first second's readings, as a client's copy of a ship can be a tick behind on any one of them (0.8 blocks at 16 b/s; found in review).
