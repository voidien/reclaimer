## bh5-orbit-reach-bound: the Helm's `getOrbit()` counts the reach in `bound` and `escapeSpeed` (2026-11-29)
Black holes Phase 5, step 15 of the plan (`docs/design/plans.md`, "Phase 5 plan"; the owner's answer n1129d-bh5-reach: "getOrbit's bound and escapeSpeed count the cut-off"; the T14's, pure part included, by the Omen's split). Nothing pulls past a black hole's reach, so an orbit whose farthest pass lies past it does not come round, and the speed that gets away is the one that reaches the rim.

- **`OrbitMath.escapeSpeed(gm, distance, reach)` (new):** the speed that, going straight out, just reaches the reach: sqrt(2 GM (1/r − 1/reach)); 0 at or past the reach, and at the middle.
- **`OrbitMath.boundWithin(elements, reach)` (new):** bound, and its farthest pass within the reach: the same test as `OrbitRules.judge` (its `leavesReach` is the opposite), so the two always agree.
- **`OrbitReadings.row`:** `bound` is `boundWithin` and `escapeSpeed` the reach's (the pull's strength read back from the circle's speed, v² = GM/r); `staysInReach` and `bound` now say the same. An orbit that would come round were the pull everywhere keeps `semiMajorAxis`, `apoapsis` and `period` even when it is not bound, so a script sees how far past the reach it goes.
- Going sideways a vessel can be faster than `escapeSpeed` and still bound (a circle at 0.8 of the reach is), so `bound` decides: the CC docs say so.
- `docs/CC_PERIPHERALS.md`'s `getOrbit()` row says the new meanings.
- **Tests.** `OrbitMathTest`: the escape speed is nought at the reach, past it and at the middle, the formula between, under the pull-everywhere one; an ellipse from 3 r to 25 r is bound as before but not within a reach of 20 r; a circle at 0.8 of the reach is within it while faster than the straight-out escape speed. `OrbitReadingsTest`: the escape speed is the reach's, and the 3 r to 25 r ellipse reads not bound with its farthest pass, 200, still given. `CCBlackHoleGameTests.aVesselsHelmReadsTheOrbitItIsOnFromItsOwnSpeed`: the real Helm's escape speed is the reach's and its circle is bound. Faults: `bound` without the reach (caught by the 3 r to 25 r ellipse), the escape speed with the pull everywhere (caught by the rim and the sideways circle), and the Helm's escape speed without the reach (caught by the real Helm's GameTest): 3 of 3 caught.

## Decisions pending (for the owner)
- `t1129a-orbit-axes-past-reach`: an orbit past the reach is not `bound` but keeps `semiMajorAxis`, `apoapsis` and `period` (the default taken: kept, so a script sees how far past it goes; the other way, drop them as for an orbit that would leave even with the pull everywhere). A CC API detail, so a question.

## Ideas for the owner
- None.
