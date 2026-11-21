## The Colossus steps a block and a quarter and walks half again as fast, as size-class data (2026-11-20, `colossus-walk`)
Colossus PR 2 (`docs/design/plans.md`, build order step 9), on the owner's answer to the Calls row `n1119m-colossus-walking` ("Steps a full block (1.25), walks 1.5 times a player (about 6.5 blocks a second), jumps as a player", as recommended, 2026-11-19). Neither number scales with `generic.scale` (checked in the game's source), so at scale 5 the Colossus stepped 0.6 like a player and stopped at every slab, and walked at a player's pace.
- `api/body/SizeClass`: two new fields, an extension point's data:
  - `step_height` (0 to 10 blocks, optional): how high a body of this class steps up. Absent keeps the body's own (0.6, a player's).
  - `walk_pace` (0.1 to 10, default 1): times its walking speed.

  Both are left out of the JSON at their defaults, so only `size_class/colossus.json` changed in `src/generated` (`"step_height": 1.25`, `"walk_pace": 1.5`). The old eight-field constructor stays and keeps a player's numbers; `walking(step, pace)` gives the same size with them, and `inOrbit()` and `parking()` keep them.
- `body/BuiltinBodies`: the Colossus size is `.walking(1.25, 1.5)`. Every other built-in size keeps a player's step and pace.
- `body/Bodies.apply` gives the body two transient modifiers from its size class, beside the reach ones:
  - `void_reclaimer:body_step` on `generic.step_height`: the size's step less the base, so the value is the size's step (0 when it has none);
  - `void_reclaimer:body_pace` on `generic.movement_speed`, `add_multiplied_total`: the pace less 1, so sprinting and effects still multiply on top.

  Both attributes sync to the client, which moves the player. A size class gone from the registry (a removed datapack) walks as a player instead of failing. Deck walking (`space/hold/Holds`) reads `getSpeed()` and `maxUpStep()`, so it gets both too. Thruster flight replaces vanilla travel, so the pace changes no flying.
- `client/camera/PaceFov`: vanilla widens the view with the walking speed, as for a speed effect, so a Colossus would have seen a quarter wider all the time. This takes the pace's share back out of `ComputeFovModifierEvent`; sprinting and flying still widen it as for a player. The event's value starts already eased by the FOV Effects setting, so the share is worked out on the raw value and taken off at the setting's weight (at 0% nothing comes off). It listens first (`HIGHEST`) and subtracts, so a mod that sets the view later still has the last word. See the pending decision below.
- The jump is unchanged: a player's.
- Docs: `docs/design/extension-points.md` (the size_class row's two fields), `docs/design/body.md` ("Colossus", the PR 2 bullet), `docs/design/plans.md` (step 9: PR 2 built; next PR 3a, the arm boxes).
- Defaults leaned on: only the owner's `n1119m-colossus-walking`. The T14's open Running-page rows for the Colossus (`t1120a-colossus-masses`, `-pieces`, `-reach`, `-prices`, `-titan-margin`) touch none of this.
- Tests:
  - `SizeClassWalkTest` (unit): no fields reads as no step and pace 1; both are read and written back; a player's numbers write neither field; out-of-range numbers are errors; `walking` keeps the other fields, and `inOrbit` and `parking` keep the walk; only the Colossus has a step and a pace.
  - `PaceFovTest` (unit): a paced body walking sees as a player walking, sprinting as a player sprinting; the flying share stays; with FOV Effects at 0% the view is untouched, and at 50% it is a player's at 50%; another listener's change before ours is kept; a pace of 1 or no walking speed changes nothing.
  - `BodyPresetGameTests.aColossusStepsUpABlockAndWalksHalfAgainAsFast`: a test player with the Colossus preset steps 1.25 and walks 1.5 times what it walks as a Mech, and as a Mech after it steps and walks at the attributes' bases again.

Seen to fail (`tools/fault.py`, 2026-11-20): 6 of 6 caught.
1. The pace not given (`times = 1.0`): the GameTest read speed 0.1000 for both bodies.
2. The step not given (`own = 0.0`): the Colossus stepped 0.600.
3. The codec's `step_height` read under another name: the game read `colossus.json` without a step, and the Colossus stepped 0.600.
4. `PaceFov` taking nothing out: three of the first `PaceFovTest`'s four tests failed (a paced body's walk seen 1.25 wide); after the review's fix, five of seven.
5. After the fix, the setting's weight dropped (`current + (rawWithoutPace(...) - raw)`): the 0% and 50% tests failed (0.75 and 0.875 where 1.0 was right).

Reviewer (the reviewer agent, 2026-11-20): three findings, all fixed in this PR.
- `PaceFov` read the event's value as raw, but NeoForge eases it by the FOV Effects setting first, so at 0% (a setting players use against motion sickness) a Colossus's view was narrowed to 0.8. Fixed as above.
- It ran at normal priority and multiplied, so a mod that pins the view first would have been narrowed again: it now runs first and subtracts.
- `PaceFovTest` fed only the raw value; it now goes through the eased value at three settings.

It checked and found nothing wrong in: `Bodies.apply` reaching login, respawn, a body change, docking and worn bodies (a dimension change keeps the modifiers on both sides); sprint, Mag Boots (legless bodies only), hover, parked bodies, held moves, crash reports (flight only) and vanilla's move check; old JSON and encoding; and the per-tick cost.

Seen in a client (2026-11-20, w21's test client, creative, on a stone floor on Ruined Earth with a one-block rise 7 blocks ahead):
- With the Colossus preset the server read step 1.25 and speed 0.15. Holding W for 2.5 s walked it from z 2000.5 to 2017.4 (about 6.8 blocks a second) and up onto the rise, y 200 to 201. With the step fault (`own = 0.0`) built in, it stopped against the rise at z 2006.5, y 200.
- Standing still (FOV Effects at its default 100%, where the reviewed fix gives the same value as the version looked at), the view with `PaceFov` taken out was wider: the rise ahead drew about 175 pixels wide against 225 with it, about the 1.25 times widening the pace would give. With `PaceFov` the view is a player's.
## Ideas for the owner
- (n1120z-debug-walk) **A `debug walk` line** (the reviewer's idea): a body's step and pace (base, modifier, value) on the server, and on the client the view's raw and final modifier. It would have shown the FOV Effects bug without judging a view's width by eye.
- (n1120z-jump-factor) **A jump number in the size class too** (the reviewer's idea): if a body's jump is ever tuned, a `jump_factor` (default 1) beside `step_height` and `walk_pace` lets a pack set all three walking numbers in one place.

## Decisions pending (for the owner)
- (n1120z-pace-fov) **Should the Colossus's faster walk widen the view?** Vanilla widens the field of view with the walking speed, so a Colossus at 1.5 times a player's pace would see about a quarter wider all the time, as under a speed effect. Default taken: no, its pace is its size, not a boost (`client/camera/PaceFov` takes that share out; sprinting still widens it). Reversible: delete `PaceFov`.
