## labels-near-marks: a label in a crowd goes the nearer way to its mark (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L188; stacked on marks-fan-out. In a crowded middle the placer stepped a label one line at a time the way it was sent, with no limit, so a label could stand far from its mark (GATE four lines up at 427 x 240) while the other side of the mark was free.

- **`KeepOut.labels`**: each label is placed both ways, over and under its mark (`label`, which keeps it clear of every label, dot and top piece either way), and goes the other way when that leaves it two lines nearer its starting place at least. A one-line step is ordinary stacking and keeps the way it was sent, so two marks close together still send their labels the same way.
- `docs/design/ui.md`, the HUD's keep-out boxes: the rule.
- Known issues: L188 deleted.
- **Test.** `KeepOutTest.aLabelInACrowdGoesTheNearerWayToItsMark`: four labels stacked over a mark send its label under it, at its mark; one label in the way still steps it a line up. The seeded checks that no label of a frame touches a mark, a label or a piece run over the new placer unchanged.

Faults caught: 1 of 1. `KeepOut.labels` never taking the other way (`if (false)`) fails `aLabelInACrowdGoesTheNearerWayToItsMark` ("the label climbed past the crowd instead of going under its mark", 98 not 155).

Client look: `hud-labels-near.png` over eight screen sizes, beside `hud-marks-fan.png` from `marks-fan-out`: "Small wreck 57 b" now stands just above the three marks at (24, 10) where the crowd below would have pushed it two lines down; no two labels overlap. At 427x240 it goes below, under "Wreck 44 b".

## Decisions pending (for the owner)
- None.
