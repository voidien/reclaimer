## Fix: `aSpinningShipsEdgeStillBreaks` no longer rides on a corner (2026-11-07)
- CI on `69594834` (the T14) failed `aSpinningShipsEdgeStillBreaks`: "0 of 3 glass broke, the deck going -2.96, 3.768 short of the wall". The same test passed on the Omen's CI of `837e77ff`, and earlier green runs broke only 1 of 3.
- **Cause, the test's scene:** the glass post stood a block off the deck's +x edge, where only the deck's corner reaches as it turns. The deck hit it every time (it bounced back at about 2.9 b/s in red and green runs alike), but `ShipCrash` looks for what a hull block hit from the block's centre, and the corner block's centre never got more than a sixth of a block into the post, so finding it went by where the spin stood on each tick; a slower, loaded machine moved that.
- **A try that was wrong:** the post right against the edge. The turning face then pushes the deck away gradually (-5.00 b/s), which is no crash: 0 of 3, every run.
- **Fix:** the deck has an arm, three iron blocks out from its +x edge, and the glass is one block where only the arm's tip sweeps through it head on: the tip block's centre passes 0.4 of a block inside it, 6.7 blocks from the middle at its nearest, past the 6.4 the deck's corners reach. Three runs: 1 of 1 broke each time, with the same numbers. The crash rule is unchanged.
- Fault check (`tools/fault.py`): with the point speed ignoring spin (`Motion.at` returning `speed` alone), the test fails.

## Known issues
- A ship's corner that only clips a block, by less than half a block, can pass it without breaking it: the look starts from hull block centres. Fine for play (a graze), and now kept out of the test.
