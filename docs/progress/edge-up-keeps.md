## 2026-12-23: Fix: the view no longer steps back at a rock's edge (`edge-up-keeps`)
- Walking round an asteroid, the first-person view snapped back about 4.5° in one frame at an edge, then caught up (known issue L226, now gone). The client's hold of the new face starts with the server's word of its up, a tick or two behind a walking client, and the next tick's frames were drawn from that old up.
- The tick an edge is crossed in still leans to the up the old hold was drawn to, and the next tick's frames start from it (`Hold.edgeUp`, `Holds.beginUp`). Drawing only: no box, eye or move goes by it, nothing is saved or sent.
- Tests: `EdgeUpTest` (the crossing's tick, the next two, two faces in one tick, a body that does not tick).
- Seen to fail, 4 of 4 faults: no up carried over, the tick begun at the new hold's own up, the second face of a corner forgetting the first's, the old up kept for good.
- Client look: 2026-12-23, `/vrclient camcheck sweep asteroid-lap@drone`, two laps at each of three speeds: PASS at x0.5, x1 and x2.0. Before the fix all three said WARN, up to 1.96° past the ease.
- Closes known issue L226.
