## HUD: marker labels go under Jade's box (2026-11-11)

- `JadeClearance` claims Jade's box each frame as a labels-only box (`HudKeepOut.claimForLabels`), and `HudKeepOut.label` keeps labels out of it as it does out of the top pieces. Marks themselves stay on their targets: only the text moves. This closes the known issue the label fix before it left open.
- The filter is the pure `KeepOut.fresh` (`KeepOutTest.aLabelsOnlyBoxMovesLabelsAndLeavesMarksAlone`; two faults caught, one each way).
- Seen in the test client at all eight GUI sizes, looking at a Station Anchor with three far marks behind the box: no label on the box.

## Known issues

- A label pushed under Jade's box at GUI 427 and 320 wide can land on Create's goggles tooltip beside the crosshair, which is Create's and claims nothing.
- A mark (the 7 px shape) can still sit on Jade's box, by choice.

## Decisions pending (for the owner)

- Marks stay put under Jade's box and only their labels move (taken alone: a mark that leaves its target misleads, and Jade's box can reach far down a small screen). Say so if marks should move too, as they do for the dust meter.
