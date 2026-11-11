## Spin gravity: the owner's numbers (2026-11-10)
From the page "Stretch Calls 11-10c" and the briefing after it: the slowest spin that pushes loose things is 0.25 rad/s "for now" (was 0.1), and a spin takes a body onto the rim from a quarter of normal gravity (was a tenth). Both are config defaults (`gravity.spinThreshold`, `gravity.spinHoldShare`); "every spinning ship pulls" and the corners stay as built, to be looked at again after testing.

- `Config`, the lang file, `docs/design/world-and-dust.md`. `aSpinningShipHoldsAPigToItsRim` now spins its deck at 2.5 rad/s (two blocks out that is 39% of normal). The Gravity, Held, MagBoots and SpinGravity GameTests pass, 95.

## Known issues (spin numbers)
- **A pig let go on a deck turning at 0.3 rad/s is kicked** (0.05 blocks a tick off its speed; `aStandingBodyLetGoIsLiftedClearNotKicked` passes at its own 0.15). Seen when that test was tried at 0.3; it is not the spin's pull (far too weak there), so it looks like the lift on letting go meeting a faster deck. Not looked into.
- With the share at a quarter, no GameTest spins a deck between the two numbers any more; the share's own check is `HoldRuleTest.aSpinTakesABodyOnlyWhereItPullsEnough`.
