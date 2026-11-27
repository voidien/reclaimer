## release-lift-margin: a body lifted clear of a deck when let go gets a real gap, not a hair's (2026-11-27)

The cause, on our side, of `HeldHandoffGameTests.aStandingBodyLetGoIsLiftedClearNotKicked` failing in some loaded runs (the known issue of flare-harm-test, 2026-11-27). A default taken alone during the solo stretch: row `n1127g-release-lift-gap` of the Running Decisions page.

- **What was seen:** with a trace in the test (the deck's pose and speeds, the pig's place, each tick), a failing run and a passing run are the same to the last digit at the release and the tick after; only the pig ends 0.078 to 0.084 blocks higher, standing on the deck. The failing tick took 3.8 ms where the others take 1.2. `Holds.liftClear` stopped at the first 0.02 step that clears, which left the pig's box 0.015 blocks from the deck's plane, and the deck's spin and drift both lie in that plane. What Sable does with a body that near a moving deck was not read (its source is not ours to read); from our side, a hair's clearance is where the two runs part.
- **The change:** `Holds.LIFT_GAP` (0.1): a body lifted clear is lifted that much further, where its box at that height is still clear of the ship, so a low ceiling is never hit; where it is not, the lift is as before. A body that needed no lift gets none.
- **Shown:** without the gap 2 of 3 loaded tries failed (both suites side by side on fresh worlds, eight busy loops beside them, a test added in a batch `weather_flare` so that `held_lift` runs 91st: `tools/gametest.sh main` and `tools/gametest.sh aero` at once after deleting `run/world` and `run-aero/world`); with a 0.1 lift on top, five loaded tries in a row passed (all 1,847 tests of the main suite each time). The loop ran the plain form (0.1 always); what ships adds only the check for room, which on the test's open deck comes to the same lift.
- Tests: `aStandingBodyLetGoIsLiftedClearNotKicked` now asks for a lift of at least 0.3 (the first clear step, 0.24, and the gap), so the gap is held by a test; the flake itself needs two suites side by side under load, which no single test makes.

Faults caught: 1 of 1 (`LIFT_GAP` set to 0: "it was not lifted clear with a gap to the deck, or lifted too far: lifted 0.240, speed 0.0272, went 0.0272, 0.0000 off"; with the gap the test logs "lifted 0.340").

Not seen in a client: 0.1 blocks more lift at the moment a tilted deck lets a standing body go.

Known issues: the gap is shown by loaded runs, not explained (what Sable does there was not read), and under a ceiling too low for it the lift is as before; the line in `docs/known-issues.md` is rewritten to say so.
