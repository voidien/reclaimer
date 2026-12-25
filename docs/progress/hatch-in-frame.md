## 2026-12-25: an open Sliding Hatch or Blast Door shows nothing past its own opening (`hatch-in-frame`)
The owner's ask of 2026-12-25 ("instead of them going straight through other blocks when they open"), answered "Fix them and add a folding door"; the folding door is its own branch.
- A panel is drawn only as far as the frame its door slides into: it goes into the edge of the opening and is gone. Before, every panel was drawn the door's whole width on, through whatever hull was there and out of a thin one.
- `hull/PanelCut` (pure) cuts a side with its texture; `SlidingHatches.beyond` counts the door's blocks between a panel and the frame; `SlidingHatchRenderer` uses both. The model's own sides are never changed. A fully open door now draws nothing.
- What opens, when a block lets things through, the speed, the saves and the computer functions are as before.
- Tests: `PanelCutTest`, and `HullGameTests.slidingHatchesJoinIntoOneDoor` for the count. FAULTS_LINE
CLIENT_LINE
