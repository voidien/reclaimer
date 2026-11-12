## Reduce flashing steadies only fast Running Lights (i159, the owner's answer, 2026-11-12)

- The owner chose "Only fast patterns (steps under a quarter second)": with `hud.reduceFlashing` on, a pattern whose steps are shorter than 0.25 s holds its brightest step (`Flashing.FAST_STEP_SECONDS`); a slower one blinks as ever. Of the built-in four that steadies Double Flash (0.1 s) and Pulse (0.2 s steps); the Beacon (1 s) blinks and Steady never did.
- The tooltip, config comment and `docs/design/ui.md` say so. Test: `FlashingTest.lessFlashingHoldsRunningLightsAtTheirBrightest` (a 0.25 s pattern still blinks).
- Not seen in the game.
