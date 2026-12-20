## Comet path (exploration phase, 2026-12-19, `comet-path`)
- `discovery/comet/CometPath`, the plan's item 5: a comet's pass as a straight line at a steady speed, worked out from five numbers (start, velocity, start tick, length) so the server and every client agree on where the head is at any tick without saving more. `plan` makes one whose nearest point to a place is 200 to 600 blocks off (the caller's numbers) at the middle of its time, level with that place, its way at most 15% up or down, from a seed.
- Nothing uses it yet: the head (`comet-head`) and the tail (`comet-tail`) come next, on top of the discovery registry (`discovery-registry`).
- Tests: `CometPathTest` (the nearest point and time over 200 seeds, the speed, the length and the climb, the seed, the pass's window, the nearest tick kept inside the pass, refused plans). Faults (tools/fault.py, run by the ship): the miss widened, the start moved off the middle, the nearest tick unclamped, the climb let up to 50%.
- Known issues: none. Not seen in a client: nothing to see yet.

## Decisions pending (for the owner)
- (n1219d-q-comet-pass) A comet passes in a straight, mostly level line (at most 15% climb) whose nearest point to the player it was planned for is 200 to 600 blocks off, at the middle of its 10 minutes; its speed is a config number to come with `comet-head` (default 6 blocks a second, so a starter body can keep up; 3,600 blocks a pass).
