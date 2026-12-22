## 2026-12-22: a body moves again at once after a change of dimension (`body-pose-after-dimension`)
- A player who changes dimension (or respawns) is a new entity with the old id and an age of 0. The pose a body holds and GeckoLib's animation controllers are both kept by id and both waited for the old age to come round again, so the body stood still in its old pose, or on the first frame of its animation, for as long as the player had been in the old dimension.
- `WearerClock` gives each wearer a time that never runs back: a new entity goes on from where the last one with its id stopped. `BodyAnimatable` holds its poses by it and hands it to GeckoLib (`getTick`).
- Tests: `WearerClockTest` (3). Seen to fail: FAULTS
- Client look: LOOK
- Known issues: `body-pose-held-after-dimension-change` is fixed and its file is gone.
