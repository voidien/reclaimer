## 2026-11-13: Black holes, Phase 1, PR 1: the kinds registry (`api.blackhole.BlackHoleKind`)
The first PR of black holes (`docs/design/plans.md`, "Black holes and the Matter Extractor"; the owner's order of 2026-11-13: after click rewind). Data and registry only: nothing places a black hole yet.

- **`void_reclaimer:black_hole_kind`**, a synced datapack registry (synced, so the look in Phase 4 can read a kind's size on the client): `radius` (the edge, in blocks), `weight` (how often a placed one is this kind; 0 never places it), `pull` (a share of the usual pull for the size: at 1 a starter Drone just escapes at three radii, the owner's starting numbers), and in edge radii `inner_band` (2), `working_band` (10) and `reach` (20). Bands out of order are refused when the pack loads.
- **Built in** (`blackhole/BuiltinBlackHoles`, through datagen): `small` (radius 8, weight 70), `medium` (24, 25), `large` (64, 5).
- Yield (a loot table per kind) comes with the Matter Extractor in Phase 6, as an optional field, so packs written now stay valid.
- Tests: GameTest `BlackHoleGameTests.blackHoleKindsLoadFromData` (the shipped kinds, and the test pack's `void_reclaimer_test:test_hole` with every field set); unit test `BlackHoleKindCodecTest` (a bare kind's defaults, bands out of order refused, the shipped kinds grow in size and rarity).
- **Fault checks (3 of 3 caught, `tools/fault.py`):** the generated `small.json` given radius 9 ("the shipped kind void_reclaimer:small loaded as ... radius=9.0"); the codec's `working_band` key renamed ("the test pack's kind loaded as ... workingBand=10.0", the default in place of the pack's 6); the band check dropped (`BlackHoleKindCodecTest.bandsOutOfOrderAreRefused`).
- Docs: `docs/design/extension-points.md` (the registry's row), `docs/design/structure.md` (`blackhole/`), `docs/design/plans.md` (Phase 1's first part built).

## Decisions pending (for the owner)
- **How often each kind comes: 70 small, 25 medium, 5 large in 100** (Running row `n1113z-bh-weights`). The plan says "most of them", "some" and "very rare"; the weights are data, so a pack or a later change moves them.

## Known issues
- None.
