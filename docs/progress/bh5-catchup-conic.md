## Black holes Phase 5: an orbit's radial timing, for the catch-up's path (2026-11-29)
- **What changed:** the first piece of the catch-up's second design, after the owner's answers `n1129j-catchup-unsafe` ("every vessel in reach, losses and all") and `n1129j-catchup-blocked`. The pure `space/OrbitPath.Conic` (`OrbitPath.of(gm, centre, at, velocity)`) holds an orbit's shape from its closest pass in the universal form: r(chi) = rp + e chi^2 C and sqrt(GM) t(chi) = e chi^3 S + rp chi, with Stumpff's functions from `OrbitMath`. From it:
  - `sinceClosest(r)`: the seconds from the closest pass, going out, to a distance, by bisection; NaN outside [rp, ra].
  - `tau0`: the time since the closest pass now, under 0 while coming in.
  - `firstAt(radius, outward)`: the seconds until it is first at a distance, going out or coming in.
  - `nextClosest()`: the seconds until its next closest pass.
  
  A circle (eccentricity under 1e-6) has no radial events. An orbit that is not bound never comes back for a pass it has made. Nothing calls it yet: the path planner (the edge, the inner band, the reach, a straight tail) is the next piece.
- **Tests:** `OrbitPathTest` (unit), against the textbook oracles to a billionth:
  - an ellipse's time by the eccentric anomaly;
  - a hyperbola's by the hyperbolic anomaly;
  - going straight out at escape speed, by the parabola's sqrt(2r^3/9GM);
  - falling from rest, by the free-fall time.
  
  Each event time, advanced to with `OrbitMath.advance`, lands at its distance going the right way, and at its closest pass. A hyperbola going out never comes back, and a circle has no events. `OrbitPathTest` 6 of 6. Either end of [rp, ra] within a share of 1e-12 of the orbit's size is that end: rounding puts a computed closest pass a hair off the true one, and at the farthest pass the distance is flat, so bisection alone missed half a lap by a hundred millionth.
- **Fault checks (`tools/fault.py`):** 5 of 5 caught, each by a readable failure:
  - the time measured from now, not from the closest pass;
  - the time since the closest pass always counted as past;
  - the next closest pass of an ellipse going out dropped;
  - the farthest pass snap dropped;
  - the circle guard dropped.

## Decisions pending (for the owner)
- None for this piece. The wake's own questions are rows `n1129k-wake-*`.
