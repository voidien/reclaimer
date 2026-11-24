## Our gray tooltip line wraps at one fixed width (2026-11-23, tooltip-width)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123n-tooltip-width`: "Build it: wrap our gray line at one fixed width, about a third of that window" (as recommended).

**Why:** the gray line under a block's name is 110 to 165 characters, and the game wraps a tooltip only where the window ends. In a 1280-wide window the box was about 850 pixels wide from the first hotbar slot and 650 from the eighth, across JEI's item list, and the same line took two rows from one slot and three from another.

**Built:** `client/TooltipWidth`, client only. As a tooltip's lines are gathered, a line whose key is one of our descriptions (`block.void_reclaimer.<name>.tooltip` or `item.void_reclaimer.<name>.tooltip`) is split at 200 GUI pixels with the game's own splitter, so it keeps its gray. The item's name, tank and dust lines, and every other mod's lines stay as they came. The lines themselves did not change.

**Defaults taken alone (on the Running page, `n1123o-tooltip-200`):**
- 200 GUI pixels. It is the width Create wraps its own descriptions at, and in the 1280 x 720 test window (GUI scale 2, 640 wide) it is 400 real pixels, just under a third of the window. A width in GUI pixels grows with the GUI scale, as the text does.
- An item's line (`DescribedItem`) is wrapped as a block's is: they are the same kind of line.

**Tests:** `TooltipWidthTest` (which keys are ours; a line of ours is split where it stood and the rest stay; a piece is not split again).

Client look: in the Inventory tab of a 1280 x 720 window, a Dust Tank hovered in the first hotbar slot and a Sub-Light Quantum Receiver in the eighth each showed a box 400 pixels wide with the gray line on four rows, the name above and "Void Reclaimer" below; the second box ended where JEI's list begins.

**Known issues:** none.

- Closes: n1123n-tooltip-width

Seen to fail: three faults, three caught (a block's name taken for its line; a vanilla item's line taken for ours; the whole line left in beside its pieces).
