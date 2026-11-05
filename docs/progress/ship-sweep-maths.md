## The ship layer: the maths of sweeping fast ships (`ship/motion/ShipShape`, `ShipSweep`)
- **Why:** the owner's choice (2026-11-05): our own sweep of fast ships' paths, so no ship passes through a wall at any speed, then the speed limit at 200 with Sable at two steps. Sable checks for contacts once a physics step.
- **Probe:** a throwaway GameTest at two steps, 200 b/s, a one-block deck flown at a one-block plate. Before the step that would cross the plate, the deck was put:
  - 0.02 into it: stopped 4 of 4, the plate broken where it hit;
  - exactly touching: stopped 4 of 4;
  - 0.02 short: passed through 4 of 4.

  So a fast ship put touching what it would meet, keeping its speed, is stopped by Sable's own contact, a real impact. It must not stop even 0.02 short.
- **Done, pure and unit tested** (the next PR puts it to work):
  - `ShipShape.boxes`: a ship's whole blocks merged into the largest boxes that fit, other parts as they are. A 5×5×5 hollow hull of 98 blocks is filled exactly by at most 10 boxes.
  - `ShipSweep.firstHit`: the earliest moment in a step that a ship's boxes, turned with it, meet any obstacle, each going its own move.
  - `BodyBoxes.firstContact`: a public way into the big-body hit boxes' existing swept test of turned boxes.
  - `VR_SABLE_STEPS` sets Sable's steps for a run (`sablePhysicsSteps`).
- **Tests:**
  - `ShipShapeTest`: a deck is one box; a hollow hull is filled exactly; an L is two boxes and a slab stays as it is.
  - `ShipSweepTest`: a thin deck going 5 meets a plate 3 ahead at 0.6; nothing is met beside the path, short of it, or already inside; a deck tilted 30 degrees meets it sooner; two ships head-on meet at 0.3; the first of two is taken.
- **Faults checked:** each was caught.

  | Fault | Caught by |
  |---|---|
  | the other's move ignored | the head-on test (0.6, not 0.3) |
  | the latest meeting taken, not the first | the first-of-two test |
  | no merging across rows and layers | the hull test (34 boxes) and the L |
