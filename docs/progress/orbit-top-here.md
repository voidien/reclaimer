## Orbital Computer: the top speed here (2026-12-12, `orbit-top-here`)

The owner's Build it on `n1211w-idea-orbit-top-readout` (the Running page, answered by 2026-12-12; the idea was the Lever A reviewer's).
- `client/hud/OrbitalComputerLines.rows(..., top)`: a row under the speeds, "TOP SPEED HERE X b/s" ("TOP HERE X b/s", "TOP X"), when `top` is above zero; the older overloads pass NaN (none).
- `client/hud/OrbitalComputerHudLine`: a body's top is `Handling.of(player).maxSpeed()` in blocks a second, the raised top of rock-orbit lever A in a big rock's field; a vessel's readout (`reading.ship()`) gets none, its top not being modelled.
- Lang: `hud.void_reclaimer.orbital.top` and its `.mid` and `.short` (provider and the generated `en_us.json`, in its sorted place).
- `docs/design/plans.md`: a line under the Orbital Computer's built PRs.

Tests: `OrbitalComputerLinesTest.aBodysTopSpeedHereIsTheRowUnderTheSpeedsAndAVesselHasNone`; `tools/fault.py` 2 of 2 caught (the row never added; the row under the speed's key).
Not seen in a client: the panel was not looked at (heavy jobs paused this stretch); the row's text states a number, not a rule; a look at the panel near a big rock is due before the next stretch ends.

## Decisions pending (for the owner)
- (n1212a-da-orbit-top-words) Decided alone, wording and layout: the top speed is its own row under the speeds, worded "TOP SPEED HERE X b/s", then "TOP HERE X b/s", then "TOP X" as the room shrinks, on a body's readout only (a vessel's top is not modelled). Keep or Undo it.
