## HUD: Jade's box shrinks on a small screen (2026-11-11)

- The owner's ask of 2026-11-11. A Jade box over half the GUI's width or a third of its height is drawn one or two whole GUI-scale steps smaller, about its centre line (`client/hud/OverlayFit`, used by `JadeClearance`). Whole steps only: the pixel font blurs at any other size. At GUI scale 1 nothing changes.
- Seen in the test client on the eight-size sheet, looking at a Station Anchor (a box 285 GUI px wide): full size at GUI 640 wide and up, half size at 480x270 and 320x240 (GUI scale 2), two thirds at 427x240 (scale 3). Sharp, centred, the frame round the text.
- `OverlayFitTest` (4 tests); two faults caught (the height limit dropped; a box that never fits left at full size).
- Full CI ran on `21ef19e8`: green in 1032 s. `HANDOFF.md` has it, and the counter starts again at 1 with this PR.

## Known issues

- Jade's own "auto scale" still applies on top; the two multiply.
- The test client's player drifts about 1.4 blocks a second in `vrtest` whatever the dampener says, which spoils a HUD sweep that needs a block in the crosshair; a barrier box with the block as one wall holds it. The cause was not looked for.

## Ideas for the owner

- **The top centre's lines and the map at the top right** (a known issue since UI 2.5): on a narrow screen a wide line can run under the Signal Mapper's map. The band could stop short of the map as it does of the dust meter (`HudSlots.topCentreBand`), but with a meter on the left and a map on the right a long line, such as a storm warning, would then be cut at GUI 320 wide. The choice is yours: cut the line, wrap it onto a second line, or move the map down. Not built.
- A `debug still` command (or a `quick.sh hold`) that zeroes the test player's speed and holds it, for HUD sheets that need something in the crosshair.
- The Station Anchor's Jade lines are long ("Left Shift + Right Button shows what it would gather"); shorter text would help at every size.
