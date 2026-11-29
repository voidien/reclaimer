## Black holes Phase 5: Kepler's laws for an orbit that catches up (2026-11-29)
- **What changed:** the first piece of the owner's answer `n1129d-bh5-catch-up` ("Catch up: Kepler propagation, a time stamp in the saved rows, a teleport on wake"), the maths alone. `OrbitMath.advance(gm, centre, at, velocity, seconds)` gives where something orbiting a pull is, and how fast it goes, some seconds later, by Kepler's laws (record `OrbitMath.Flight`).
  - It handles any orbit, ellipse, parabola or hyperbola, through the universal variable and Stumpff's functions (Curtis, algorithms 3.3 and 3.4), solved by Newton's method.
  - A bound orbit goes round its whole laps first, so days away cost no more than one lap.
  - It is pure inverse-square, as the game's pull is inside its reach. An orbit whose farthest pass leaves the reach does not fly this path; `OrbitMath.boundWithin` tells them apart, and the next piece will use it.
  - Nothing calls it yet. Two pieces are still to come: a time stamp in `ShipResume`'s saved rows (a saved-data change), and the teleport on wake. Both get the reviewer.
- **Tests:** `OrbitAdvanceTest` (unit):
  - a quarter lap of a circle turns it a quarter round at the same speed;
  - an ellipse comes back to its start after a lap, keeping its energy and angular momentum on the way;
  - 5,000 laps and a quarter land where a quarter lap does, and a circle 1,000 and three quarter laps on is three quarters round;
  - over 12 s it follows the path that the game's own pull (`OrbitMath.pull`) traces in thousandth-of-a-second steps, to within a hundredth of a block;
  - a hyperbola goes out, keeping its energy and angular momentum;
  - with no time, no pull, or at the middle, nothing bends.
  
  `OrbitAdvanceTest` 6 of 6, and `OrbitMathTest` 21 of 21 as before.
- **Fault checks (`tools/fault.py`):** 6 of 6 caught, each by a readable failure: a lap half as long; Stumpff's S with the wrong sign; the hyperbolic C with the wrong sign; the speed's g-dot taken as 1; the f-dot's sign; no pull leaving it standing still. The halved lap was missed at first: 5,000 and a quarter laps and a quarter lap land alike under any lap that divides one, so the test now also checks where a circle must be after 1,000 and three quarter laps.

## Decisions pending (for the owner)
- None. This is the maths the answer named.
