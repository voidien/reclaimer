## Black holes Phase 6 PR 3: a vessel's standing names which black hole it is round (2026-11-30)
- **What changed:** `VesselStanding` (the read API of where a vessel stands round a black hole) gains `hole`, that black hole's own key (its region's, `BlackHoleField.key`), the same for every vessel round it and different for any other, so the Matter Extractor's sharing rule and an addon can tell two of one kind apart (row `n1130a-bh6-api`; idea `n1129h-standing-hole-id`). The older three-part constructor is kept and names `VesselStanding.NO_HOLE`, which no black hole's key can be (the smallest region is 4,000 blocks, so the world border's regions are far from it). The look in `BlackHoleOrbits` fills it in. Nothing reads it yet: the extractor's server pass is PR 6.
- **Tests:** `VesselStandingTest` (the older form names no black hole; the regions inside the world border each have their own key and none is `NO_HOLE`); `BlackHoleOrbitGameTests.aDeckOnACircleIsCountedInOrbitAfterItsSeconds` (a deck counted in orbit names the black hole it circles).
- **Fault checks (`tools/fault.py`):** FAULTS_RESULT
- **Review:** REVIEW_RESULT
- Not seen in a client: no text a player reads.

## Decisions pending (for the owner)
- None: row `n1130a-bh6-api` already holds this PR's default.
