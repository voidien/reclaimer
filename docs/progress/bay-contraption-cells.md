## 2026-12-23: a Repair Bay leaves turning blocks alone (`bay-contraption-cells`)
- Known issue `bay-copy-contraption-cells`: a bearing, piston or gantry aboard holds its blocks while it moves, so their places stand empty. A damaged ship held just then got ghosts there, and a repair built a second propeller where the first one would land.
- The bay reads which places the contraptions aboard took their blocks from (`BayCopies.movingCells`, by `MovingParts.aboard`). Such a place is not lacked (`BayCopy.Cell.MOVING`), and does not count towards a split.
- A clean hold while something turns keeps the old copy's blocks at those places. Before, the copy lost the propeller, and a blade broken off later could not come back.
- `debug bay diff` counts the blocks on a moving contraption.
- Closed too: `control-setting-write`. A row carries no choice with an option over 32 characters (`ControlRows.carried`), and the screen sends steps, never an option's id, so nothing a player does can send one too long.
- Tests: `BayCopyGameTests.aBlockABearingTurnsIsNeitherLostNorForgotten`; `BayCopyTest` (two), `BayDiffReadoutTest`.
- Seen to fail: 4 of 4 faults (no moving places read; the kept copy without them; the pure rule without them; the readout naming another count).
- Not seen in a client: nothing new to see but a ghost that is not there.
- Known issues: narrowed to a piston that stops elsewhere than at the last clean hold (`bay-copy-contraption-cells`).
