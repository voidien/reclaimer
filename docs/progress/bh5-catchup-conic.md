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
  
  Each event time, advanced to with `OrbitMath.advance`, lands at its distance going the right way, and at its closest pass. A hyperbola going out never comes back, and a circle has no events. RESULTS_LINE
- **Fault checks (`tools/fault.py`):** FAULTS_LINE

## Decisions pending (for the owner)
- None for this piece. The wake's own questions are rows `n1129k-wake-*`.
