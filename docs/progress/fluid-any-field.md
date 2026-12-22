## 2026-12-22: Our poured fluids flow in any gravity field, and stay put without one (`fluid-any-field`)
- A pool of one of our seven fluids flows inside any gravity field in deep space: a Gravity Generator's floor, wall, point or pushing field, and a big asteroid's own (the owner's answer on row n1221i-fluid-blocks-field). Before, only a field that pulls near world-down did it.
- **What a player sees:** the pool flows as water does in normal gravity, always toward the world's down, however the field pulls. A Minecraft fluid knows no other way, so by a wall's field a pool still runs down past the wall and does not lie against it. Aboard a ship it runs down the ship's own blocks.
- Where no field reaches, every block of a pool stays where it is, the flowing ones too (row n1221i-fluid-blocks-flowing); they no longer drain away. Switch the field off and the pool stands as it was; take its source and the flowed blocks still stand. Switch the field on again and they settle: a fed pool goes on flowing, an unfed one dries up. Fluid that ran past a field's edge hangs there.
- A flowing block left in zero-G is not taken by a bucket, as water's is not: light a field over it, place a block in it, or drain it with a hose pulley.
- `HeldFluids` notes what zero-G holds, so a field that changes wakes it at once; random ticks wake a pool from before a restart, or one a ship's field moves over.
- Tests: `GravityFieldTest.anyPullPullsWhicheverWayItGoesAndNoneDoesNot`; `PouredFluidGameTests.aPoolFlowsUnderAWallsPullKeepsStillWithoutItAndSettlesWhenItIsBack` and `aPoolFlowsUnderAPointsPullFromAboveAndARandomTickWakesOneNothingNoted`. SEEN
- CLIENT
- Known issues: none.

## Decisions pending (for the owner)
- (n1222y-q-fluid-sideways) Which way does a pool flow in a wall's or a point's field? Built: down the world's down, as in normal gravity. Choices: keep that (recommended: vanilla's fluid flow, drawing and Create's pulleys all know only down); or keep still in a field that is not near upright, as before this change.
- (n1222y-da-held-fluids) Decided alone: at most 4,096 held blocks a level are woken at once when a field comes on; any past that wake at a random tick, within a few minutes.
