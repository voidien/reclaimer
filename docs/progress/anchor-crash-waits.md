## 2026-12-21: the Anchor crash test waits for the hold (`anchor-crash-waits`)

The red main on f01eef2df (GitHub run 50865833024, seed 4028559149): `anAnchoredStationOutlivesACrashBeforeRestart` read "the Anchor did not take hold before the save: holds true, holding false, told []" 5 ticks after the deck was marked a station. An Anchor takes hold at its own block entity's tick, and in a new ship's plot that tick can come later than a fixed few ticks on a slow machine: the same kind of cause as `loaded-area-blocks-tick`, there for world chunks.

- The test now waits for the hold itself (`thenWaitUntil(anchor.holding())`, the test's timeout of 300 ticks ending the wait), and its failure says when the Anchor loaded and last ticked (`setDownFacts`). What it checks once held is unchanged: it holds, addons heard "anchored" once, then the save and the crash.
- Tests: the restart test `anAnchoredStationOutlivesACrash` passes; a fault that never lets it take hold is caught.

Not seen in a client: test only.
