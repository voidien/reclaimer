## bh5-cc-orbit-margin: the Helm's `getOrbit()` tells the band, the margin over the inner band and whether the orbit stays in reach (2026-11-29)
Black holes Phase 5, step 9 of the plan (`docs/design/plans.md`, "Phase 5 plan"; the T14's CC lane, given by the Omen). It reads `space/OrbitRules` (`bh5-orbit-rules`, f9cbda241) for a computer; nothing else changes.

- **`OrbitReadings.row`** takes the black hole's inner and working bands and adds, after the orbit's own numbers: `band` (`"inside"`, `"inner"`, `"working"`, `"outer"` or `"beyond"`, from `OrbitRules.band` at the vessel's distance), `innerBand` and `workingBand`, `periapsisMargin` (`OrbitRules.judge`'s: the closest pass less the inner band, under 0 inside it) and `staysInReach` (not `leavesReach`: bound, its farthest pass within the reach); the three distances in blocks and again in edge radii (`innerBandR`, `workingBandR`, `periapsisMarginR`). All additive: `bound` keeps its meaning (its change waits on `n1129d-bh5-reach`), and the line is the kind's `inner_band` (`n1129d-bh5-inner-line`).
- `HelmPeripheral.getOrbit` passes the pulling black hole's `innerBand()` and `workingBand()`.
- `docs/CC_PERIPHERALS.md`'s `getOrbit()` row names the new fields.
- **Tests.** `OrbitReadingsTest` (unit, a black hole of edge 8: inner 16, working 80, reach 160): an ellipse from 30 to 60 reads `"working"`, the bands in blocks and in r, a margin of 14 (1.75 r) and stays in reach; an ellipse from 3 r to 25 r is bound and does not stay in reach; a fall straight in has a margin of −16 (−2 r); each distance reads its band, a band holding its outer side; an orbit that is not bound does not stay in reach; the key sets carry the new names. `CCBlackHoleGameTests.aVesselsHelmReadsTheOrbitItIsOnFromItsOwnSpeed`: the circle half the reach out reads the band of the vessel's distance now (the default kind's working band ends exactly there, 10 r of 20 r, so the deck's middle half a block out reads `"outer"`, and the test takes the band from the distance rather than asserting `"working"`), the black hole's own bands, a margin of its closest pass less the inner band, above 0, and stays in reach. Faults: the margin read as the bare closest pass (in the unit test and in the GameTest), `staysInReach` read as `bound`, and the Helm passing the edge for the inner band: 4 of 4 caught.

## Decided alone, yours to undo
- `t1129a-da-cc-orbit-names`: the new `getOrbit()` names, `band` in lower case and the three edge-radii values as `innerBandR`, `workingBandR` and `periapsisMarginR` (no CC reading gave a value in r before, so `R` is the first such suffix).

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
