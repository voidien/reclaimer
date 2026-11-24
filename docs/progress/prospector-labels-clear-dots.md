## An Ore Prospector's label no longer covers another ore's mark (2026-11-23, prospector-labels-clear-dots)
**Asked by:** nobody: the known-issues sweep of the stretch of 2026-11-23 (order item 3), fixed alone under the briefing's latitude for UI and clear bugs. On the Running page as `n1123r-prospector-labels`.

**Why:** the known issue read "Two Ore Prospector labels sit on top of each other when their marks are close (Zinc and Quartz at one rock)". A look in the client found what it was. The labels themselves never overlapped (the placer keeps them a line apart). A label goes over its mark in the screen's lower half and under it in the upper half, and nothing kept it off another ore's mark: with Quartz one block over Zinc 24 blocks away, their marks 8 px apart, Zinc's label sat on Quartz's mark; and with the pair either side of the middle line each label went towards the other mark, so both marks were under text and the names read in the wrong order.

**Changed (client only, the Ore Prospector's layer):**
- A label steps past the marks of the other ores as it steps past labels, to where that mark's own label would sit (`KeepOut.label` with `dots`, `HudKeepOut.label(..., dots)`).
- Two ores whose marks are within a label's reach of each other send their labels the same way, the way of the one placed first (the nearer), so across the middle line they stack on one side of the pair instead of crossing (`KeepOut.labelOver`).
- The layer draws every mark first and the labels after (`OreProspectorLayer.render`). Marks side by side, or far apart, are placed as before.
- `docs/design/ui.md` ("HUD slots") says so. The line is gone from `docs/known-issues.md`.

**Tests:** `KeepOutTest.aLabelStepsPastAnotherMarksDot` and `twoMarksCloseTogetherSendTheirLabelsTheSameWay` (the second places the pair as the layer does and fails if either label's rows touch either mark's).

Seen to fail: two faults, two caught (`tools/fault.py`, unit): the step past a dot switched off ("over the dot it would have covered ==> expected: <104> but was: <112>", and the pair's test), and the shared way taken out of `labelOver` ("as the mark placed just under it ==> expected: <true> but was: <false>").

Client look: (2026-11-23, the branch's worktree, a copy of `vrtest`, a Mech with an Ore Prospector fitted through the Body tab) before the change, Quartz over Zinc at 24 blocks: aimed between them, both labels lay over both marks and the crosshair; aimed higher, Zinc's label covered Quartz's mark. After it, both aims show "Quartz Asteroid Ore 24 b" over "Zinc Asteroid Ore 24 b" over the white mark over the grey one, nothing covered. Zinc and Quartz side by side at 12 blocks read the same before and after: the two marks, the two labels stacked under them.

**Known issues:** none new. The other marker layers (wrecks, stations, relics, the death mark, the Dust Sensor's cloud, the Gravimeter, the way home, black holes) keep the old rule: a label of theirs can still cover another mark, theirs or an ore's.

## Ideas for the owner
- (n1123r-labels-clear-every-mark) **Every layer's label keeps off every mark.** Tonight's rule is the Ore Prospector's alone. The marks could go into the one placer all layers share (`HudKeepOut`), as the labels are, so a station's label steps past a wreck's mark too. It needs each layer to draw its marks before any label, which is a change to nine layers' drawing order: one PR, client only.
- (n1123r-preset-full-one-of-each-sensor) **`body preset <player> <chassis> full` fits one of each sensor.** It fills every sensor mount with a Dust Sensor, so a look at the Ore Prospector, the Wreck Finder or the Relic Scanner starts with `body remove`, `give` and three clicks in the Body tab. One of each kind in turn, as it already does for the tools, would make "full" show every sensor's HUD at once.
